import java.util.ArrayList;
import java.util.Scanner;

public class StudentGradeManager {

    static class Student {
        String name;
        double score;

        Student(String name, double score) {
            this.name = name;
            this.score = score;
        }
    }

    static class Stats {
        double average;
        double highest;
        double lowest;
        String topStudent;
        String bottomStudent;
    }

    private final ArrayList<Student> students = new ArrayList<>();
    private final Scanner scanner = new Scanner(System.in);

    public static void main(String[] args) {
        new StudentGradeManager().run();
    }

    private void loadSampleData() {
        students.add(new Student("Alice", 92.5));
        students.add(new Student("Bob", 76.0));
        students.add(new Student("Charlie", 88.0));
        students.add(new Student("Diana", 65.5));
        students.add(new Student("Ethan", 99.0));
    }

    private void run() {
        loadSampleData();
        boolean running = true;
        System.out.println("=== Student Grade Management System ===");
        System.out.println("(" + students.size() + " sample students loaded)\n");

        while (running) {
            printMenu();
            int choice = readInt("Choose an option: ");

            switch (choice) {
                case 1 -> addStudent();
                case 2 -> removeStudent();
                case 3 -> displayAllStudents();
                case 4 -> displaySummaryReport();
                case 5 -> {
                    System.out.println("Exiting. Goodbye!");
                    running = false;
                }
                default -> System.out.println("Invalid option. Please choose 1-5.\n");
            }
        }
        // Not closing the System.in-backed scanner: it's about to exit anyway,
        // and closing it here would make System.in unusable if this class is
        // ever reused (e.g., called again from a test harness or wrapper).
    }

    private void printMenu() {
        System.out.println("----------------------------------------");
        System.out.println("1. Add student");
        System.out.println("2. Remove student");
        System.out.println("3. Display all students");
        System.out.println("4. Display summary report (avg/high/low)");
        System.out.println("5. Exit");
        System.out.println("----------------------------------------");
    }

    private void addStudent() {
        String name = readNonEmptyLine("Enter student name: ");
        double score = readDouble("Enter score for " + name + " (0-100): ", 0, 100);
        students.add(new Student(name, score));
        System.out.println("Added: " + name + " -> " + score + "\n");
    }

    private void removeStudent() {
        if (students.isEmpty()) {
            System.out.println("No students to remove.\n");
            return;
        }
        String name = readNonEmptyLine("Enter the name of the student to remove: ");

        int indexToRemove = -1;
        for (int i = 0; i < students.size(); i++) {
            if (students.get(i).name.equalsIgnoreCase(name)) {
                indexToRemove = i;
                break;
            }
        }

        if (indexToRemove == -1) {
            System.out.println("Student \"" + name + "\" not found.\n");
        } else {
            Student removed = students.remove(indexToRemove);
            System.out.println("Removed: " + removed.name + " (" + removed.score + ")\n");
        }
    }

    private void displayAllStudents() {
        if (students.isEmpty()) {
            System.out.println("No students recorded yet.\n");
            return;
        }
        System.out.println("\n--- All Students ---");
        System.out.printf("%-4s %-20s %s%n", "No.", "Name", "Score");
        for (int i = 0; i < students.size(); i++) {
            Student s = students.get(i);
            System.out.printf("%-4d %-20s %.2f%n", i + 1, s.name, s.score);
        }
        System.out.println();
    }

    private Stats computeStats() {
        Stats stats = new Stats();
        double sum = 0;
        double max = Double.NEGATIVE_INFINITY;
        double min = Double.POSITIVE_INFINITY;
        String maxName = null;
        String minName = null;

        for (Student s : students) {
            sum += s.score;
            if (s.score > max) {
                max = s.score;
                maxName = s.name;
            }
            if (s.score < min) {
                min = s.score;
                minName = s.name;
            }
        }

        stats.average = sum / students.size();
        stats.highest = max;
        stats.lowest = min;
        stats.topStudent = maxName;
        stats.bottomStudent = minName;
        return stats;
    }

    private void displaySummaryReport() {
        if (students.isEmpty()) {
            System.out.println("No students recorded yet. Add students first.\n");
            return;
        }

        Stats stats = computeStats();

        System.out.println("\n========== Summary Report ==========");
        System.out.println("Total students : " + students.size());
        System.out.printf ("Average score  : %.2f%n", stats.average);
        System.out.printf ("Highest score  : %.2f (%s)%n", stats.highest, stats.topStudent);
        System.out.printf ("Lowest score   : %.2f (%s)%n", stats.lowest, stats.bottomStudent);
        System.out.println("=====================================\n");
    }

    private String readNonEmptyLine(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            if (!line.isEmpty()) {
                return line;
            }
            System.out.println("Name cannot be empty.");
        }
    }

    private int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid whole number.");
            }
        }
    }

    private double readDouble(String prompt, double min, double max) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                double value = Double.parseDouble(line);
                if (value < min || value > max) {
                    System.out.println("Score must be between " + min + " and " + max + ".");
                    continue;
                }
                return value;
            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }
}
