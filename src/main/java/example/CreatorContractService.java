package example;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public final class CreatorContractService {
    private final HttpClient http;
    private final String apiKey;
    private final String baseUrl;
    private final String bucket;

    public CreatorContractService(HttpClient http, String apiKey, String baseUrl, String bucket) {
        this.http = http;
        this.apiKey = apiKey;
        this.baseUrl = baseUrl.replaceAll("/+$", "").replaceAll("/v1$", "");
        this.bucket = bucket;
    }

    public String signCourseContract(String courseTitle, int subscribers, String deliveryFormat,
                                     String certPem, String keyPem) throws IOException, InterruptedException {
        String decision = ContractDecision.decide(courseTitle, subscribers, deliveryFormat);
        if (!"READY_FOR_SIGNING".equals(decision)) throw new IllegalArgumentException("contract needs review");
        call("POST", "/v1/storage/bucket/create", "{\"name\":\"" + json(bucket) + "\"}");
        String html = "<h1>Course creator contract</h1><p>" + json(courseTitle)
                + "</p><p>Subscribers: " + subscribers + "</p><p>Delivery: " + json(deliveryFormat) + "</p>";
        JsonObject generated = call("POST", "/v1/pdf/generate", "{\"html\":\"" + json(html)
                + "\",\"page_size\":\"A4\",\"orientation\":\"portrait\",\"store\":true}");
        JsonObject signed = call("POST", "/v1/pdf/sign", "{\"pdf\":\"" + json(pdfReference(generated))
                + "\",\"cert_pem\":\"" + json(certPem) + "\",\"key_pem\":\"" + json(keyPem)
                + "\",\"reason\":\"course creator agreement\"}");
        String key = "courses/" + slug(courseTitle) + "/signed-contract.pdf";
        JsonObject putLink = call("POST", "/v1/storage/object/presign/" + segment(bucket) + "/" + segment(key),
                "{\"op\":\"put\",\"expires_seconds\":900,\"content_type\":\"application/pdf\",\"idempotency_key\":\"" + slug(courseTitle) + "\"}");
        byte[] document = pdfBytes(signed);
        HttpRequest.Builder upload = HttpRequest.newBuilder(URI.create(required(putLink, "url")))
                .timeout(Duration.ofSeconds(30));
        if (putLink.has("headers") && putLink.get("headers").isJsonObject()) {
            for (var header : putLink.getAsJsonObject("headers").entrySet()) {
                upload.header(header.getKey(), header.getValue().getAsString());
            }
        }
        if (!putLink.has("headers") || !putLink.getAsJsonObject("headers").keySet().stream()
                .anyMatch(name -> name.equalsIgnoreCase("Content-Type"))) {
            upload.header("Content-Type", "application/pdf");
        }
        HttpResponse<Void> stored = http.send(upload.PUT(HttpRequest.BodyPublishers.ofByteArray(document)).build(),
                HttpResponse.BodyHandlers.discarding());
        if (stored.statusCode() < 200 || stored.statusCode() >= 300)
            throw new IOException("Presigned upload failed: HTTP " + stored.statusCode());
        return required(call("POST", "/v1/storage/object/presign/" + segment(bucket) + "/" + segment(key),
                "{\"op\":\"get\",\"expires_seconds\":600,\"response_disposition\":\"attachment\"}"), "url");
    }

    private JsonObject call(String method, String path, String body) throws IOException, InterruptedException {
        for (int attempt = 0; attempt < 3; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + apiKey).header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 429 && attempt < 2) {
                Thread.sleep(Math.max(1, retryAfter(response)) * 1000L * (1L << attempt));
                continue;
            }
            JsonObject envelope;
            try { envelope = JsonParser.parseString(response.body()).getAsJsonObject(); }
            catch (RuntimeException e) { throw new IOException("Invalid Infrai JSON: HTTP " + response.statusCode(), e); }
            if (response.statusCode() < 200 || response.statusCode() >= 300
                    || !envelope.has("ok") || !envelope.get("ok").getAsBoolean())
                throw new IOException("Infrai request rejected: HTTP " + response.statusCode() + " " + envelope);
            if (!envelope.has("data") || !envelope.get("data").isJsonObject())
                throw new IOException("Infrai response missing data object");
            return envelope.getAsJsonObject("data");
        }
        throw new IOException("request attempts exhausted");
    }

    private static String required(JsonObject data, String field) throws IOException {
        if (!data.has(field) || !data.get(field).isJsonPrimitive()
                || !data.get(field).getAsJsonPrimitive().isString() || data.get(field).getAsString().isBlank())
            throw new IOException("Infrai response missing " + field);
        return data.get(field).getAsString();
    }

    private static String pdfReference(JsonObject data) throws IOException {
        for (String field : new String[]{"pdf_base64", "base64", "pdf", "download_url", "url"}) {
            if (data.has(field) && data.get(field).isJsonPrimitive()) return required(data, field);
        }
        throw new IOException("Infrai response missing PDF content or URL");
    }

    private byte[] pdfBytes(JsonObject data) throws IOException, InterruptedException {
        String value = pdfReference(data);
        if (value.startsWith("https://") || value.startsWith("http://")) {
            HttpResponse<byte[]> response = http.send(HttpRequest.newBuilder(URI.create(value))
                    .timeout(Duration.ofSeconds(30)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw new IOException("PDF download failed: HTTP " + response.statusCode());
            return response.body();
        }
        if (value.startsWith("data:")) value = value.substring(value.indexOf(',') + 1);
        try { return Base64.getDecoder().decode(value); }
        catch (IllegalArgumentException e) { throw new IOException("Invalid PDF base64", e); }
    }

    private static String segment(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static long retryAfter(HttpResponse<String> response) {
        try { return Long.parseLong(response.headers().firstValue("Retry-After").orElse("1")); }
        catch (NumberFormatException ignored) { return 1; }
    }

    private static String json(String value) { String encoded = new Gson().toJson(value); return encoded.substring(1, encoded.length() - 1); }
    private static String slug(String value) { return value.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", ""); }
}
