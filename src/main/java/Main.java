import java.io.File;
import java.io.PrintStream;
import java.io.FileOutputStream;
import java.util.Scanner;
import java.util.Set;
import java.util.List;
import java.util.ArrayList;

public class Main {
    static class Job {
        int jobNum;
        List<Process> processes;
        String command;
        
        Job(int jobNum, List<Process> processes, String command) {
            this.jobNum = jobNum;
            this.processes = processes;
            this.command = command;
        }

        boolean isAlive() {
            if (processes.isEmpty()) return false;
            boolean lastAlive = processes.get(processes.size() - 1).isAlive();
            if (!lastAlive) {
                for (int i = 0; i < processes.size() - 1; i++) {
                    processes.get(i).destroy();
                }
            }
            return lastAlive;
        }
    }
    
    static List<Job> jobsList = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        Set<String> builtins = Set.of("echo", "exit", "type", "pwd", "cd", "jobs");
        File currentDir = new File(System.getProperty("user.dir"));

        while (true) {
            List<Job> reaped = new ArrayList<>();
            for (int i = 0; i < jobsList.size(); i++) {
                Job job = jobsList.get(i);
                if (!job.isAlive()) {
                    String marker = " ";
                    if (i == jobsList.size() - 1) {
                        marker = "+";
                    } else if (i == jobsList.size() - 2) {
                        marker = "-";
                    }
                    String cmdStr = job.command;
                    if (cmdStr.endsWith("&")) {
                        cmdStr = cmdStr.substring(0, cmdStr.length() - 1).trim();
                    }
                    System.out.println("[" + job.jobNum + "]" + marker + "  " + String.format("%-24s", "Done") + cmdStr);
                    reaped.add(job);
                }
            }
            jobsList.removeAll(reaped);

            System.out.print("$ ");
            
            if (!scanner.hasNextLine()) {
                break; 
            }
            
            String commandLine = scanner.nextLine().trim();
            if (commandLine.isEmpty()) continue;

            List<String> pipelineStages = splitPipeline(commandLine);
            if (pipelineStages.size() > 1) {
                // Parse args for all stages
                List<List<String>> allStagesArgs = new ArrayList<>();
                for (String stage : pipelineStages) {
                    allStagesArgs.add(parseCommandLine(stage.trim()));
                }

                // Check background execution
                boolean isPipelineBackground = false;
                List<String> lastStageArgs = allStagesArgs.get(allStagesArgs.size() - 1);
                if (!lastStageArgs.isEmpty() && lastStageArgs.get(lastStageArgs.size() - 1).equals("&")) {
                    isPipelineBackground = true;
                    lastStageArgs.remove(lastStageArgs.size() - 1);
                }

                // Check and resolve executables for all stages
                List<File> exeFiles = new ArrayList<>();
                boolean allFound = true;
                for (int i = 0; i < allStagesArgs.size(); i++) {
                    List<String> argsList = allStagesArgs.get(i);
                    if (argsList.isEmpty()) {
                        allFound = false;
                        break;
                    }
                    String prog = argsList.get(0);
                    File exe = findExecutable(prog, currentDir);
                    if (exe == null) {
                        System.err.println(prog + ": command not found");
                        allFound = false;
                        break;
                    }
                    exeFiles.add(exe);
                }

                if (allFound) {
                    try {
                        List<ProcessBuilder> builders = new ArrayList<>();
                        for (int i = 0; i < allStagesArgs.size(); i++) {
                            List<String> argsList = allStagesArgs.get(i);
                            File exe = exeFiles.get(i);

                            // Replace the program name with resolved absolute path
                            List<String> cmdLineArgs = new ArrayList<>(argsList);
                            cmdLineArgs.set(0, exe.getAbsolutePath());

                            ProcessBuilder pb = new ProcessBuilder(cmdLineArgs);
                            pb.directory(currentDir);

                            // Parse redirection for this stage
                            String redirectFile = null;
                            boolean redirectStdout = false;
                            boolean appendStdout = false;
                            String redirectErrFile = null;
                            boolean redirectStderr = false;
                            boolean appendStderr = false;

                            for (int j = 0; j < cmdLineArgs.size(); j++) {
                                String arg = cmdLineArgs.get(j);
                                if (arg.equals(">") || arg.equals("1>")) {
                                    if (j + 1 < cmdLineArgs.size()) {
                                        redirectFile = cmdLineArgs.get(j + 1);
                                        redirectStdout = true;
                                        appendStdout = false;
                                        cmdLineArgs.remove(j + 1);
                                        cmdLineArgs.remove(j);
                                        j--;
                                    }
                                } else if (arg.equals(">>") || arg.equals("1>>")) {
                                    if (j + 1 < cmdLineArgs.size()) {
                                        redirectFile = cmdLineArgs.get(j + 1);
                                        redirectStdout = true;
                                        appendStdout = true;
                                        cmdLineArgs.remove(j + 1);
                                        cmdLineArgs.remove(j);
                                        j--;
                                    }
                                } else if (arg.equals("2>")) {
                                    if (j + 1 < cmdLineArgs.size()) {
                                        redirectErrFile = cmdLineArgs.get(j + 1);
                                        redirectStderr = true;
                                        appendStderr = false;
                                        cmdLineArgs.remove(j + 1);
                                        cmdLineArgs.remove(j);
                                        j--;
                                    }
                                } else if (arg.equals("2>>")) {
                                    if (j + 1 < cmdLineArgs.size()) {
                                        redirectErrFile = cmdLineArgs.get(j + 1);
                                        redirectStderr = true;
                                        appendStderr = true;
                                        cmdLineArgs.remove(j + 1);
                                        cmdLineArgs.remove(j);
                                        j--;
                                    }
                                }
                            }

                            // Apply arguments back to process builder
                            pb.command(cmdLineArgs);

                            // Redirection settings
                            // 1. Stderr redirection
                            if (redirectStderr) {
                                File file = new File(redirectErrFile);
                                if (!file.isAbsolute()) {
                                    file = new File(currentDir, redirectErrFile);
                                }
                                if (appendStderr) {
                                    pb.redirectError(ProcessBuilder.Redirect.appendTo(file));
                                } else {
                                    pb.redirectError(ProcessBuilder.Redirect.to(file));
                                }
                            } else {
                                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                            }

                            // 2. Stdout redirection (only for the last stage)
                            if (i == allStagesArgs.size() - 1) {
                                if (redirectStdout) {
                                    File file = new File(redirectFile);
                                    if (!file.isAbsolute()) {
                                        file = new File(currentDir, redirectFile);
                                    }
                                    if (appendStdout) {
                                        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(file));
                                    } else {
                                        pb.redirectOutput(ProcessBuilder.Redirect.to(file));
                                    }
                                } else {
                                    pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                                }
                            }

                            builders.add(pb);
                        }

                        List<Process> pipeline = ProcessBuilder.startPipeline(builders);
                        if (isPipelineBackground) {
                            // Assign job number dynamically
                            int nextJobNum = 1;
                            if (!jobsList.isEmpty()) {
                                int maxJobNum = 0;
                                for (Job j : jobsList) {
                                    if (j.jobNum > maxJobNum) {
                                        maxJobNum = j.jobNum;
                                    }
                                }
                                nextJobNum = maxJobNum + 1;
                            }
                            Process lastProcess = pipeline.get(pipeline.size() - 1);
                            System.out.println("[" + nextJobNum + "] " + lastProcess.pid());
                            jobsList.add(new Job(nextJobNum, pipeline, commandLine));
                        } else {
                            // Foreground pipeline: wait for the last process first
                            Process lastProcess = pipeline.get(pipeline.size() - 1);
                            lastProcess.waitFor();
                            // Clean up/destroy other processes in the pipeline to prevent hangs/leaks
                            for (int i = 0; i < pipeline.size() - 1; i++) {
                                pipeline.get(i).destroy();
                            }
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
                continue;
            }
            
            List<String> parsedArgs = parseCommandLine(commandLine);
            if (parsedArgs.isEmpty()) continue;
            
            boolean isBackground = false;
            if (parsedArgs.get(parsedArgs.size() - 1).equals("&")) {
                isBackground = true;
                parsedArgs.remove(parsedArgs.size() - 1);
            }
            if (parsedArgs.isEmpty()) continue;
            
            // Extract redirection
            String redirectFile = null;
            boolean redirectStdout = false;
            boolean appendStdout = false;
            String redirectErrFile = null;
            boolean redirectStderr = false;
            boolean appendStderr = false;
            
            for (int i = 0; i < parsedArgs.size(); i++) {
                String arg = parsedArgs.get(i);
                if (arg.equals(">") || arg.equals("1>")) {
                    if (i + 1 < parsedArgs.size()) {
                        redirectFile = parsedArgs.get(i + 1);
                        redirectStdout = true;
                        appendStdout = false;
                        parsedArgs.remove(i + 1);
                        parsedArgs.remove(i);
                        i--;
                    }
                } else if (arg.equals(">>") || arg.equals("1>>")) {
                    if (i + 1 < parsedArgs.size()) {
                        redirectFile = parsedArgs.get(i + 1);
                        redirectStdout = true;
                        appendStdout = true;
                        parsedArgs.remove(i + 1);
                        parsedArgs.remove(i);
                        i--;
                    }
                } else if (arg.equals("2>")) {
                    if (i + 1 < parsedArgs.size()) {
                        redirectErrFile = parsedArgs.get(i + 1);
                        redirectStderr = true;
                        appendStderr = false;
                        parsedArgs.remove(i + 1);
                        parsedArgs.remove(i);
                        i--;
                    }
                } else if (arg.equals("2>>")) {
                    if (i + 1 < parsedArgs.size()) {
                        redirectErrFile = parsedArgs.get(i + 1);
                        redirectStderr = true;
                        appendStderr = true;
                        parsedArgs.remove(i + 1);
                        parsedArgs.remove(i);
                        i--;
                    }
                }
            }
            
            PrintStream originalOut = System.out;
            PrintStream redirectOutStream = null;
            if (redirectStdout) {
                try {
                    File file = new File(redirectFile);
                    if (!file.isAbsolute()) {
                        file = new File(currentDir, redirectFile);
                    }
                    File parent = file.getParentFile();
                    if (parent != null) {
                        parent.mkdirs();
                    }
                    redirectOutStream = new PrintStream(new FileOutputStream(file, appendStdout));
                    System.setOut(redirectOutStream);
                } catch (Exception e) {
                    System.err.println("Error redirecting output: " + e.getMessage());
                    continue;
                }
            }
            
            PrintStream originalErr = System.err;
            PrintStream redirectErrStream = null;
            if (redirectStderr) {
                try {
                    File file = new File(redirectErrFile);
                    if (!file.isAbsolute()) {
                        file = new File(currentDir, redirectErrFile);
                    }
                    File parent = file.getParentFile();
                    if (parent != null) {
                        parent.mkdirs();
                    }
                    redirectErrStream = new PrintStream(new FileOutputStream(file, appendStderr));
                    System.setErr(redirectErrStream);
                } catch (Exception e) {
                    System.err.println("Error redirecting error output: " + e.getMessage());
                    continue;
                }
            }
            
            try {
                String baseCommand = parsedArgs.get(0);
                
                if (baseCommand.equals("exit")) {
                    break; 
                }
                
                if (baseCommand.equals("pwd")) {
                    System.out.println(currentDir.getAbsolutePath());
                    continue;
                }

                if (baseCommand.equals("jobs")) {
                    List<Job> toRemove = new ArrayList<>();
                    
                    for (int i = 0; i < jobsList.size(); i++) {
                        Job job = jobsList.get(i);
                        boolean isAlive = job.isAlive();
                        
                        String marker = " ";
                        if (i == jobsList.size() - 1) {
                            marker = "+";
                        } else if (i == jobsList.size() - 2) {
                            marker = "-";
                        }
                        
                        if (isAlive) {
                            System.out.println("[" + job.jobNum + "]" + marker + "  " + String.format("%-24s", "Running") + job.command);
                        } else {
                            String cmdStr = job.command;
                            if (cmdStr.endsWith("&")) {
                                cmdStr = cmdStr.substring(0, cmdStr.length() - 1).trim();
                            }
                            System.out.println("[" + job.jobNum + "]" + marker + "  " + String.format("%-24s", "Done") + cmdStr);
                            toRemove.add(job);
                        }
                    }
                    
                    jobsList.removeAll(toRemove);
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
                            System.err.println("cd: " + targetDir + ": No such file or directory");
                        }
                    } catch (Exception e) {
                        System.err.println("cd: " + targetDir + ": No such file or directory");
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
                                System.err.println(target + ": not found");
                            }
                        }
                    }
                    continue;
                }
                
                String programName = baseCommand;
                boolean found = false;
                File exeFile = findExecutable(programName, currentDir);

                if (exeFile != null) {
                    try {
                        ProcessBuilder pb = new ProcessBuilder(parsedArgs);
                        pb.directory(currentDir);
                        if (redirectStdout) {
                            File file = new File(redirectFile);
                            if (!file.isAbsolute()) {
                                file = new File(currentDir, redirectFile);
                            }
                            if (appendStdout) {
                                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(file));
                            } else {
                                pb.redirectOutput(ProcessBuilder.Redirect.to(file));
                            }
                        } else {
                            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        }
                        if (redirectStderr) {
                            File file = new File(redirectErrFile);
                            if (!file.isAbsolute()) {
                                file = new File(currentDir, redirectErrFile);
                            }
                            if (appendStderr) {
                                pb.redirectError(ProcessBuilder.Redirect.appendTo(file));
                            } else {
                                pb.redirectError(ProcessBuilder.Redirect.to(file));
                            }
                        } else {
                            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        }
                        pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                        
                        Process process = pb.start();
                        if (isBackground) {
                            int nextJobNum = 1;
                            if (!jobsList.isEmpty()) {
                                int maxJobNum = 0;
                                for (Job j : jobsList) {
                                    if (j.jobNum > maxJobNum) {
                                        maxJobNum = j.jobNum;
                                    }
                                }
                                nextJobNum = maxJobNum + 1;
                            }
                            System.out.println("[" + nextJobNum + "] " + process.pid());
                            jobsList.add(new Job(nextJobNum, List.of(process), commandLine));
                        } else {
                            process.waitFor();
                        }
                        found = true;
                    } catch (Exception e) {
                        // handle exception
                    }
                }
                
                if (!found) {
                    System.err.println(commandLine + ": command not found");
                }
            } finally {
                if (redirectStdout && redirectOutStream != null) {
                    redirectOutStream.close();
                    System.setOut(originalOut);
                }
                if (redirectStderr && redirectErrStream != null) {
                    redirectErrStream.close();
                    System.setErr(originalErr);
                }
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

    public static List<String> splitPipeline(String commandLine) {
        List<String> stages = new ArrayList<>();
        StringBuilder currentStage = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean escaped = false;

        for (int i = 0; i < commandLine.length(); i++) {
            char c = commandLine.charAt(i);

            if (escaped) {
                currentStage.append(c);
                escaped = false;
            } else if (c == '\\') {
                currentStage.append(c);
                if (!inSingleQuotes) {
                    escaped = true;
                }
            } else if (c == '\'') {
                currentStage.append(c);
                if (!inDoubleQuotes) {
                    inSingleQuotes = !inSingleQuotes;
                }
            } else if (c == '"') {
                currentStage.append(c);
                if (!inSingleQuotes) {
                    inDoubleQuotes = !inDoubleQuotes;
                }
            } else if (c == '|' && !inSingleQuotes && !inDoubleQuotes) {
                stages.add(currentStage.toString());
                currentStage.setLength(0);
            } else {
                currentStage.append(c);
            }
        }
        stages.add(currentStage.toString());
        return stages;
    }

    public static File findExecutable(String programName, File currentDir) {
        if (programName.startsWith("/") || programName.startsWith("./") || programName.startsWith("../") || programName.contains("/")) {
            File file = new File(programName);
            if (!file.isAbsolute()) {
                file = new File(currentDir, programName);
            }
            try {
                file = file.getCanonicalFile();
            } catch (Exception e) {}
            if (file.exists() && file.isFile() && file.canExecute()) {
                return file;
            }
        } else {
            String pathEnv = System.getenv("PATH");
            if (pathEnv != null) {
                String[] paths = pathEnv.split(":");
                for (String path : paths) {
                    File file = new File(path, programName);
                    if (file.exists() && file.isFile() && file.canExecute()) {
                        return file;
                    }
                }
            }
        }
        return null;
    }
}