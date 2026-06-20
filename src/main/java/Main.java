import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            
            if (!scanner.hasNextLine()) {
                break; 
            }
            
            String command = scanner.nextLine().trim();
            
            if (command.equals("exit") || command.startsWith("exit ")) {
                break; 
            }
            
            // Handle the echo builtin command
            if (command.startsWith("echo ")) {
                // Print everything after "echo " (which is index 5 onwards)
                System.out.println(command.substring(5));
                continue;
            }
            
            if (!command.isEmpty()) {
                System.out.println(command + ": command not found");
            }
        }
        
        scanner.close();
    }
}