package example;

import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;

public final class RunCreatorContract {
    public static void main(String[] args) throws Exception {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) throw new IllegalStateException("INFRAI_API_KEY is required");
        String base_url="https://api.infrai.cc/v1";
        String base = System.getenv().getOrDefault("INFRAI_BASE_URL", base_url);
        String bucket = System.getenv().getOrDefault("INFRAI_BUCKET", "course-contracts");
        CreatorContractService service = new CreatorContractService(HttpClient.newHttpClient(), key, base, bucket);
        String link = service.signCourseContract("Spring Algebra", 120, "video", readPem("INFRAI_CERT_PEM_FILE"), readPem("INFRAI_KEY_PEM_FILE"));
        System.out.println(link);
    }

    private static String readPem(String variable) throws Exception {
        String file = System.getenv(variable);
        if (file == null || file.isBlank()) throw new IllegalStateException(variable + " is required");
        return Files.readString(Path.of(file));
    }
}
