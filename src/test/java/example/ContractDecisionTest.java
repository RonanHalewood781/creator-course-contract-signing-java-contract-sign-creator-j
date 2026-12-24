package example;

public final class ContractDecisionTest {
    public static void main(String[] args) {
        String result = ContractDecision.decide("Spring Algebra", 120, "video");
        if (!"READY_FOR_SIGNING".equals(result)) throw new AssertionError(result);
        if (!"NEEDS_REVIEW".equals(ContractDecision.decide("", 120, "video"))) throw new AssertionError("empty title");
        System.out.println("contract decision test passed");
    }
}
