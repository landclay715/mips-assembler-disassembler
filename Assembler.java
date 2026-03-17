import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


public class Assembler {

    private static final Map<String, Integer> labelMap = new HashMap<>();

    private static final Map<String, Integer> dataLabelMap = new HashMap<>();


    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Error: Usage: java assembler <input_file>");
            return;
        }
        Path input = Paths.get(args[0]);
        File inputFile = input.toFile();
        File outputFile = getMhcOutputFile(inputFile);

        String[] lines = getLines(inputFile);


        int instrIndex = 0;
        int dataAddr = 0x10010000;
        boolean inData = false;
        for (String raw : lines) {
            String line = stripComment(raw).trim();
            if (line.isEmpty()) continue;
            if (line.equals(".data")){ inData = true; continue;}
            if (line.equals(".text")){ inData = false; continue;}

            if (inData){

                if (line.contains(":")){
                    String label = line.substring(0, line.indexOf(':')).trim();
                    dataLabelMap.put(label, dataAddr);
                    dataAddr += 4;
                }
                continue;
            }
            if (line.startsWith(".")) continue;
            if (line.endsWith(":")){
                labelMap.put(line.substring(0, line.length()- 1), instrIndex);
            } else {
                instrIndex++;
            }
        }

        List<String> outputLines = new ArrayList<>();
        instrIndex = 0;
        inData = false;
        for (String raw : lines) {
            String line = stripComment(raw).trim();
            if (line.isEmpty() || line.isBlank()) continue;
            if (line.equals(".data")) { inData = true; outputLines.add("# .data"); continue;}
            if (line.equals(".text")) { inData = false; outputLines.add("# .text"); continue;}

            if (inData || line.startsWith(".") || line.endsWith(":")){
                outputLines.add("# " + line);
                continue;
            }

            String binary = translateToMhc(line, instrIndex);
            outputLines.add(binary);
            instrIndex++;
        }

        writeOutput(outputFile, outputLines.toArray(new String[0]));
    }

    private static String translateToMhc(String line, int instrIndex) {
        // split mnemonic from operands
        int spaceIdx = line.indexOf(' ');
        String instruction = (spaceIdx == -1) ? line : line.substring(0, spaceIdx).trim();
        String operandStr = (spaceIdx == -1) ? "" : line.substring(spaceIdx + 1).trim();
        String[] argParts = operandStr.isEmpty() ? new String[0] : operandStr.split("\\s*,\\s*");


        switch (instruction) {

            case "add": {
                // add $rd, $rs, $rt
                String rd = convertRegister(argParts[0]);
                String rs = convertRegister(argParts[1]);
                String rt = convertRegister(argParts[2]);
                return "000000" + rs  + rt + rd + "00000100000";
            }
            case "sub": {
                String rd = convertRegister(argParts[0]);
                String rs = convertRegister(argParts[1]);
                String rt = convertRegister(argParts[2]);
                return "000000" + rs + rt + rd + "00000100010";

            }
            case "move": {
                String rd = convertRegister(argParts[0]);
                String rs = convertRegister(argParts[1]);
                return "000000" + rs + "00000" + rd + "00000100000";
            }
            case "jr": {
                String rs = convertRegister(argParts[0]);
                return "000000" + rs + "000000000000000001000";
            }
            case "syscall": {
                return "00000000000000000000000000001100";
            }
            // Immediate-types
            case "addi": {
                String rt = convertRegister(argParts[0]);
                String rs = convertRegister(argParts[1]);
                String imm = convertImmediate(argParts[2], 16);
                return "001000" + rs + rt + imm;
            }
            case "li": {
                String rt = convertRegister(argParts[0]);
                String imm = convertImmediate(argParts[1], 16);
                return "00100010000" + rt + imm;
            }
            case "la": {
                String rt = convertRegister(argParts[0]);
                String label = argParts[1].trim();
                int addr = labelMap.getOrDefault(label, 0);
                String imm = String.format("%16s", Integer.toBinaryString(addr & 0xFFFF)).replace(' ', '0');
                return "00100100000" + rt + imm;
            }
            case "lw": {
                String rt = convertRegister(argParts[0]);
                String[] base = parseOffsetBase(argParts[1]);
                String imm = convertImmediate(base[0], 16);
                String rs = convertRegister(base[1]);
                return "100011" + rs + rt + imm;
            }
            case "sw": {
                String rt = convertRegister(argParts[0]);
                String[] base = parseOffsetBase(argParts[1]);
                String imm = convertImmediate(base[0], 16);
                String rs = convertRegister(base[1]);
                return "101011" + rs +  rt + imm;
            }
            case "beq": {
                String rs = convertRegister(argParts[0]);
                String rt = convertRegister(argParts[1]);
                String offset = resolveBranchOffset(argParts[2], instrIndex);
                return "000100" + rs + rt + offset;
            }
            case "bne": {
                String rs = convertRegister(argParts[0]);
                String rt = convertRegister(argParts[1]);
                String offset = resolveBranchOffset(argParts[2], instrIndex);
                return "000101" + rs + rt + offset;
            }
            // Jumps :))))
            case "j": {
                String target = resolveJumpTarget(argParts[0]);
                return "000010" + target;
            }
            case "jal": {
                String target = resolveJumpTarget(argParts[0]);
                return "000011" + target;
            }
        }
        System.out.println("Warning: unknown instruction ");
        return "00000000000000000000000000000000";

    }

    // Check if line is a comment or not
    private static String stripComment(String line) {
        int idx = line.indexOf('#');
        return (idx == -1) ? line : line.substring(0, idx);
    }

    private static String[] parseOffsetBase(String operand) {
        int parenOpen = operand.indexOf('(');
        int parenClose = operand.indexOf(')');
        String offset = operand.substring(0, parenOpen).trim();
        String reg = operand.substring(parenOpen + 1, parenClose).trim();
        return new String[]{offset, reg};
    }

    private static String resolveBranchOffset(String label, int instrIndex) {
        label = label.trim();
        int targetIndex = labelMap.getOrDefault(label, 0);
        int offset = targetIndex - (instrIndex + 1);
        return String.format("%16s", Integer.toBinaryString(offset & 0xFFFF)).replace(' ', '0');
    }

    private static String resolveJumpTarget(String label) {
        label = label.trim();
        int addr = labelMap.getOrDefault(label, 0);
        return String.format("%26s", Integer.toBinaryString(addr & 0x3FFFFFF)).replace(' ', '0');
    }

    private static String convertImmediate(String val, int bits) {
        int imm = Integer.parseInt(val.trim());
        return String.format("%" + bits + "s", Integer.toBinaryString(imm & ((1 << bits) - 1))).replace(' ', '0');
    }

    private static String convertRegister(String reg) {
        reg = reg.trim();
        if (!reg.startsWith("$")) throw new IllegalArgumentException("Invalid register: " + reg);

        // Named registers
        switch (reg) {
            case "$zero":
                return "00000";
            case "$at":
                return "00001";
            case "$v0":
                return "00010";
            case "$v1":
                return "00011";
            case "$a0":
                return "00100";
            case "$a1":
                return "00101";
            case "$a2":
                return "00110";
            case "$a3":
                return "00111";
            case "$t0":
                return "01000";
            case "$t1":
                return "01001";
            case "$t2":
                return "01010";
            case "$t3":
                return "01011";
            case "$t4":
                return "01100";
            case "$t5":
                return "01101";
            case "$t6":
                return "01110";
            case "$t7":
                return "01111";
            case "$s0":
                return "10000";
            case "$s1":
                return "10001";
            case "$s2":
                return "10010";
            case "$s3":
                return "10011";
            case "$s4":
                return "10100";
            case "$s5":
                return "10101";
            case "$s6":
                return "10110";
            case "$s7":
                return "10111";
            case "$t8":
                return "11000";
            case "$t9":
                return "11001";
            case "$gp":
                return "11100";
            case "$sp":
                return "11101";
            case "$fp":
                return "11110";
            case "$ra":
                return "11111";
        }

        // Numeric: $0 .. $31
        String numStr = reg.substring(1);
        try {
            int n = Integer.parseInt(numStr);
            return String.format("%5s", Integer.toBinaryString(n)).replace(' ', '0');
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Unknown register: " + reg);
        }
    }
    private static void writeOutput(File outputFile, String[] outputLines){
        try {
            Files.write(outputFile.toPath(), String.join("\n", outputLines).getBytes(StandardCharsets.UTF_8));
            System.out.println("Output written to: " + outputFile.getAbsolutePath());
        } catch (IOException e) {
            System.out.println("Error writing file: " + e.getMessage());
        }
    }

    private static File getMhcOutputFile(File inputFile) {
        String outputFileName = inputFile.getName().replace(".asm", ".mhc");
        return new File(inputFile.getParent(), outputFileName);
    }

    private static String[] getLines(File inputFile) {
        try (BufferedReader reader = Files.newBufferedReader(inputFile.toPath(), StandardCharsets.UTF_8)) {
            return reader.lines().toArray(String[]::new);
        } catch (IOException e) {
            System.out.println("Error reading file: " + e.getMessage());
            return new String[0];
        }
    }
}
