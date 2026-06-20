import java.util.Scanner;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        
        // Using a Set for O(1) lookups makes it easy to add more builtins later
        Set<String> builtins = Set.of("echo", "exit", "type");

        while (true) {
            System.out.print("$ ");
            
            if (!scanner.hasNextLine()) {
                break; 
            }
            
            String command = scanner.nextLine().trim();
            
            if (command.equals("exit") || command.startsWith("exit ")) {
                break; 
            }
            
            if (command.startsWith("echo ")) {
                System.out.println(command.substring(5));
                continue;
            }
            
            // Handle the type builtin command
            if (command.startsWith("type ")) {
                String target = command.substring(5);
                if (builtins.contains(target)) {
                    System.out.println(target + " is a shell builtin");
                } else {
                    System.out.println(target + ": not found");
                }
                continue;
            }
            
            if (!command.isEmpty()) {
                System.out.println(command + ": command not found");
            }
        }
        
        scanner.close();
    }
}