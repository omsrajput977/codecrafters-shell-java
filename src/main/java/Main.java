import java.io.File;
import java.util.Scanner;
import java.util.Set;
import java.util.List;
import java.util.ArrayList;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        Set<String> builtins = Set.of("echo", "exit", "type", "pwd", "cd");
        File currentDir = new File(System.getProperty("user.dir"));

        while (true) {
            System.out.print("$ ");
            
            if (!scanner.hasNextLine()) {
                break; 
            }
            
            String commandLine = scanner.nextLine().trim();
            if (commandLine.isEmpty()) continue;
            
            List<String> parsedArgs = parseCommandLine(commandLine);
            if (parsedArgs.isEmpty()) continue;
            
            String baseCommand = parsedArgs.get(0);
            
            if (baseCommand.equals("exit")) {
                break; 
            }
            
            if (baseCommand.equals("pwd")) {
                System.out.println(currentDir.getAbsolutePath());
                continue;
            }

            if (baseCommand.equals("cd")) {
                String targetDir = parsedArgs.size() > 1 ? parsedArgs.get(1) : "~";
                if (targetDir.startsWith("~")) {
                    String home = System.getenv("HOME");
                    if (home == null) {
                        home = System.getProperty("user.home");
                    }
                    targetDir = home + targetDir.substring(1);
                }
                File file = new File(targetDir);
                if (!file.isAbsolute()) {
                    file = new File(currentDir, targetDir);
                }
                try {
                    file = file.getCanonicalFile();
                    if (file.exists() && file.isDirectory()) {
                        currentDir = file;
                        System.setProperty("user.dir", currentDir.getAbsolutePath());
                    } else {
                        System.out.println("cd: " + targetDir + ": No such file or directory");
                    }
                } catch (Exception e) {
                    System.out.println("cd: " + targetDir + ": No such file or directory");
                }
                continue;
            }
            
            if (baseCommand.equals("echo")) {
                List<String> echoArgs = parsedArgs.subList(1, parsedArgs.size());
                System.out.println(String.join(" ", echoArgs));
                continue;
            }
            
            // Handle the type builtin command
            if (baseCommand.equals("type")) {
                if (parsedArgs.size() > 1) {
                    String target = parsedArgs.get(1);
                    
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
                }
                continue;
            }
            
            // Handle external programs
            String programName = baseCommand;
            boolean found = false;
            File exeFile = null;

            if (programName.startsWith("/") || programName.startsWith("./") || programName.startsWith("../") || programName.contains("/")) {
                File file = new File(programName);
                if (!file.isAbsolute()) {
                    file = new File(currentDir, programName);
                }
                if (file.exists() && file.isFile() && file.canExecute()) {
                    exeFile = file;
                }
            } else {
                String pathEnv = System.getenv("PATH");
                if (pathEnv != null) {
                    String[] paths = pathEnv.split(":");
                    for (String path : paths) {
                        File file = new File(path, programName);
                        if (file.exists() && file.isFile() && file.canExecute()) {
                            exeFile = file;
                            break;
                        }
                    }
                }
            }

            if (exeFile != null) {
                try {
                    ProcessBuilder pb = new ProcessBuilder(parsedArgs);
                    pb.directory(currentDir);
                    pb.inheritIO();
                    Process process = pb.start();
                    process.waitFor();
                    found = true;
                } catch (Exception e) {
                    // handle exception
                }
            }
            
            if (!found) {
                System.out.println(commandLine + ": command not found");
            }
        }
        
        scanner.close();
    }

    public static List<String> parseCommandLine(String commandLine) {
        List<String> args = new ArrayList<>();
        StringBuilder currentArg = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean inWord = false;

        for (int i = 0; i < commandLine.length(); i++) {
            char c = commandLine.charAt(i);

            if (inSingleQuotes) {
                if (c == '\'') {
                    inSingleQuotes = false;
                } else {
                    currentArg.append(c);
                }
            } else if (inDoubleQuotes) {
                if (c == '\\') {
                    if (i + 1 < commandLine.length()) {
                        char next = commandLine.charAt(i + 1);
                        if (next == '"' || next == '\\' || next == '$' || next == '`') {
                            currentArg.append(next);
                            i++;
                        } else {
                            currentArg.append(c);
                        }
                    } else {
                        currentArg.append(c);
                    }
                } else if (c == '"') {
                    inDoubleQuotes = false;
                } else {
                    currentArg.append(c);
                }
            } else {
                if (c == '\\') {
                    if (i + 1 < commandLine.length()) {
                        currentArg.append(commandLine.charAt(i + 1));
                        i++;
                        inWord = true;
                    }
                } else if (c == '\'') {
                    inSingleQuotes = true;
                    inWord = true;
                } else if (c == '"') {
                    inDoubleQuotes = true;
                    inWord = true;
                } else if (c == ' ' || c == '\t') {
                    if (inWord) {
                        args.add(currentArg.toString());
                        currentArg.setLength(0);
                        inWord = false;
                    }
                } else {
                    inWord = true;
                    currentArg.append(c);
                }
            }
        }

        if (inWord) {
            args.add(currentArg.toString());
        }

        return args;
    }
}