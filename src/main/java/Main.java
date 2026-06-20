import java.io.File;
import java.util.Scanner;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        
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
                    String pathEnv = System.getenv("PATH");
                    boolean found = false;
                    
                    if (pathEnv != null) {
                        // Split the PATH variable by the colon delimiter
                        String[] paths = pathEnv.split(":");
                        
                        for (String path : paths) {
                            File file = new File(path, target);
                            // Check if the file exists and has execute permissions
                            if (file.exists() && file.isFile() && file.canExecute()) {
                                System.out.println(target + " is " + file.getAbsolutePath());
                                found = true;
                                break; // Stop searching once found
                            }
                        }
                    }
                    
                    if (!found) {
                        System.out.println(target + ": not found");
                    }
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