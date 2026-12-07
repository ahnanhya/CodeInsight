
public class Sample {

    public static void main(String[] args) {

        // 1. Empty catch block
        try {
            int result = 100 / 0;
        } catch (Exception e) {

        }

        // 2. Poor variable naming
        int a = 15;
        String temp = "CodeLens";
        int val = 35;

        // 3. Unused local variable
        int unusedCount = 200;

        // 4. Magic number
        int employeeAge = 30;
        double marks = 92.5;

        // 5. Call methods for testing
        veryLongMethod();
        bad_method_name();
        duplicateFirst();
        duplicateSecond();

        // 6. Too many parameters
        calculateResult(10, 20, 30, 40, 50, 60);

        // 7. Deep nesting
        verifyConditions();
    }

    // 8. Long method
    public static void veryLongMethod() {
        System.out.println("Test statement 1");
        System.out.println("Test statement 2");
        System.out.println("Test statement 3");
        System.out.println("Test statement 4");
        System.out.println("Test statement 5");
        System.out.println("Test statement 6");
        System.out.println("Test statement 7");
        System.out.println("Test statement 8");
        System.out.println("Test statement 9");
        System.out.println("Test statement 10");
        System.out.println("Test statement 11");
        System.out.println("Test statement 12");
        System.out.println("Test statement 13");
        System.out.println("Test statement 14");
        System.out.println("Test statement 15");
        System.out.println("Test statement 16");
        System.out.println("Test statement 17");
        System.out.println("Test statement 18");
        System.out.println("Test statement 19");
        System.out.println("Test statement 20");
        System.out.println("Test statement 21");
        System.out.println("Test statement 22");
        System.out.println("Test statement 23");
        System.out.println("Test statement 24");
        System.out.println("Test statement 25");
        System.out.println("Test statement 26");
        System.out.println("Test statement 27");
        System.out.println("Test statement 28");
        System.out.println("Test statement 29");
        System.out.println("Test statement 30");
        System.out.println("Test statement 31");
    }

    // 9. Poor method naming
    public static void bad_method_name() {
        System.out.println("Testing poor method naming");
    }

    // 10. Duplicate code
    public static void duplicateFirst() {
        System.out.println("Alpha statement");
        System.out.println("Beta statement");
        System.out.println("Gamma statement");
    }

    public static void duplicateSecond() {
        System.out.println("Alpha statement");
        System.out.println("Beta statement");
        System.out.println("Gamma statement");
    }

    // Too many parameters
    public static void calculateResult(
            int first, int second, int third,
            int fourth, int fifth, int sixth) {
        System.out.println("Calculating result");
    }

    // Deep nesting
    public static void verifyConditions() {
        if (true) {
            if (true) {
                if (true) {
                    if (true) {
                        System.out.println("Nested condition detected");
                    }
                }
            }
        }
    }

    // Empty method
    public static void emptyMethod() {

    }
}
