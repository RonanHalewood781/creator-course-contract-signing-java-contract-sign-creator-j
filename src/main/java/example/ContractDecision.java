package example;

public final class ContractDecision {
    private ContractDecision() {}

    public static String decide(String courseTitle, int subscribers, String deliveryFormat) {
        if (courseTitle == null || courseTitle.isBlank() || subscribers < 1
                || deliveryFormat == null || deliveryFormat.isBlank()) {
            return "NEEDS_REVIEW";
        }
        return "READY_FOR_SIGNING";
    }
}
