import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        // A shell typically runs in a continuous loop
        while (true) {
            System.out.print("$ ");
            
            // Check if there is more input to read (handles EOF gracefully)
            if (!scanner.hasNextLine()) {
                break; 
            }
            
            String command = scanner.nextLine().trim();
            
            // Ignore empty inputs (just pressing Enter)
            if (!command.isEmpty()) {
                System.out.println(command + ": command not found");
            }
        }
        
        scanner.close();
    }
}