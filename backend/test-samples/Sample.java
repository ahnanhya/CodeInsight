
public class Sample {

    public static void main(String[] args) {

        // 1. Empty catch block
        try {
            int result = 10 / 0;
        } catch (Exception e) {

        }

        // 2. Poor variable naming
        int x = 10;
        String tmp = "Hello";
        int data = 25;

        // 3. Unused local variable
        int unusedValue = 100;

        // 4. Magic number
        int studentAge = 25;
        double percentage = 85.5;

        // 5. Call methods for testing
        longMethod();
        BadMethod();
        duplicateOne();
        duplicateTwo();

        // 6. Too many parameters
        calculateDetails(1, 2, 3, 4, 5, 6);

        // 7. Deep nesting
        checkConditions();
    }

    // 8. Long method
    public static void longMethod() {
        System.out.println("Line 1");
        System.out.println("Line 2");
        System.out.println("Line 3");
        System.out.println("Line 4");
        System.out.println("Line 5");
        System.out.println("Line 6");
        System.out.println("Line 7");
        System.out.println("Line 8");
        System.out.println("Line 9");
        System.out.println("Line 10");
        System.out.println("Line 11");
        System.out.println("Line 12");
        System.out.println("Line 13");
        System.out.println("Line 14");
        System.out.println("Line 15");
        System.out.println("Line 16");
        System.out.println("Line 17");
        System.out.println("Line 18");
        System.out.println("Line 19");
        System.out.println("Line 20");
        System.out.println("Line 21");
        System.out.println("Line 22");
        System.out.println("Line 23");
        System.out.println("Line 24");
        System.out.println("Line 25");
        System.out.println("Line 26");
        System.out.println("Line 27");
        System.out.println("Line 28");
        System.out.println("Line 29");
        System.out.println("Line 30");
        System.out.println("Line 31");
    }

    // 9. Poor method naming
    public static void BadMethod() {
        System.out.println("Testing method naming");
    }

    // 10. Duplicate code
    public static void duplicateOne() {
        System.out.println("First statement");
        System.out.println("Second statement");
        System.out.println("Third statement");
    }

    public static void duplicateTwo() {
        System.out.println("First statement");
        System.out.println("Second statement");
        System.out.println("Third statement");
    }

    // Too many parameters
    public static void calculateDetails(
            int a, int b, int c, int d, int e, int f) {
        System.out.println("Calculating details");
    }

    // Deep nesting
    public static void checkConditions() {
        if (true) {
            if (true) {
                if (true) {
                    if (true) {
                        System.out.println("Deep nesting detected");
                    }
                }
            }
        }
    }

    // Empty method
    public static void emptyMethod() {

    }
}
