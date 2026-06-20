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
            
            // Handle the exit builtin command
            // CodeCrafters sometimes tests with "exit" or "exit 0", so handling both is safe
            if (command.equals("exit") || command.startsWith("exit ")) {
                break; 
            }
            
            if (!command.isEmpty()) {
                System.out.println(command + ": command not found");
            }
        }
        
        scanner.close();
    }
}