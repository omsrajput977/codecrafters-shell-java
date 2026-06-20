import java.io.File;
import java.util.Scanner;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        Set<String> builtins = Set.of("echo", "exit", "type", "pwd");

        while (true) {
            System.out.print("$ ");
            
            if (!scanner.hasNextLine()) {
                break; 
            }
            
            String command = scanner.nextLine().trim();
            if (command.isEmpty()) continue;
            
            if (command.equals("exit") || command.startsWith("exit ")) {
                break; 
            }
            
            if (command.equals("pwd")) {
                System.out.println(System.getProperty("user.dir"));
                continue;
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
                        String[] paths = pathEnv.split(":");
                        for (String path : paths) {
                            File file = new File(path, target);
                            if (file.exists() && file.isFile() && file.canExecute()) {
                                System.out.println(target + " is " + file.getAbsolutePath());
                                found = true;
                                break;
                            }
                        }
                    }
                    if (!found) {
                        System.out.println(target + ": not found");
                    }
                }
                continue;
            }
            
            // Handle external programs
            String[] parts = command.split(" ");
            String programName = parts[0];
            String pathEnv = System.getenv("PATH");
            boolean found = false;
            
            if (pathEnv != null) {
                String[] paths = pathEnv.split(":");
                for (String path : paths) {
                    File file = new File(path, programName);
                    
                    if (file.exists() && file.isFile() && file.canExecute()) {
                        // FIX: We no longer overwrite parts[0] with the absolute path.
                        // We leave it as the base command name so Arg #0 matches exactly.
                        
                        ProcessBuilder pb = new ProcessBuilder(parts);
                        pb.inheritIO(); 
                        Process process = pb.start();
                        process.waitFor(); 
                        
                        found = true;
                        break;
                    }
                }
            }
            
            if (!found) {
                System.out.println(command + ": command not found");
            }
        }
        
        scanner.close();
    }
}