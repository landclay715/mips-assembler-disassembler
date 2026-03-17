import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public class Disassembler {

    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Error: Usage: java Disassembler <input_file>");
            return;
        }

        File inputFile = Paths.get(args[0]).toFile();
        File outputFile = getAsmOutputFile(inputFile);

        String[] lines = getLines(inputFile);
        List<String> outputLines = new ArrayList<>();

        outputLines.add(".text");

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();

            if (line.isEmpty() || line.startsWith("#")) {
                outputLines.add(line);
                continue;
            }
            String bits = line.replace(" ", " ");
            if (bits.length() != 32) {
                System.out.println("Warning: line " + (i + 1) + " is not 32 bits, skip.");

                outputLines.add("# bad line: " + line);
                continue;
            }
            String asm = disassemble(bits, i);
            outputLines.add(asm);
        }
        writeOutput(outputFile, outputLines.toArray(new String[0]));
    }

    // DISASSEMBLER

    private static String disassemble(String bits, int instrIndex) {
        String opcode = bits.substring(0, 6);

        switch (opcode) {

            case "000000":
                return decodeRType(bits);

            case "001000": { // addi
                String rs = regName(bits.substring(6, 11));
                String rt = regName(bits.substring(11, 16));
                int imm = signExtend16(bits.substring(16));

                if (rs.equals("$zero")) {
                    return "li " + rt + ", " + imm;
                }
                return "addi" + rt + ", " + rs + ", " + imm;
            }

            case "001001": { // li and la
                String rs = regName(bits.substring(6, 11));
                String rt = regName(bits.substring(11, 16));
                int imm = signExtend16(bits.substring(16));
                if (rs.equals("$zero")) {
                    return "li " + rt + ", " + imm;
                }
                return "addiu " + rt + ", " + rs + ", " + imm;
            }
            case "100011": { // lw
                String rs = regName(bits.substring(6, 11));
                String rt = regName(bits.substring(11, 16));
                int offset = signExtend16(bits.substring(16));
                return "lw " + rt + ", " + offset + "(" + rs + ")";
            }
            case "101011": { // sw
                String rs = regName(bits.substring(6, 11));
                String rt = regName(bits.substring(11, 16));
                int offset = signExtend16(bits.substring(16));
                return "sw " + rt + ", " + offset + "(" + rs + ")";
            }
            case "000100": { //beq
                String rs = regName(bits.substring(6, 11));
                String rt = regName(bits.substring(11, 16));
                int offset = signExtend16(bits.substring(16));
                int targetIdx = instrIndex + 1 + offset;
                return "beq " + rs + "," + rt + ", label_" + targetIdx;
            }
            case "000101": { //bne
                String rs = regName(bits.substring(6, 11));
                String rt = regName(bits.substring(11, 16));
                int offset = signExtend16(bits.substring(16));
                int targetIdx = instrIndex + 1 + offset;
                return "bne " + rs + "," + rt + ", label_" + targetIdx;
            }
            case "000010": { // j
                int target = Integer.parseInt(bits.substring(6),2);
                return "j label_" + target;
            }
            case "000011": { // jal
                int target = Integer.parseInt(bits.substring(6),2);
                return "j label_" + target;
            }
            default:
                return "# unknown opcode " + opcode + " : " + bits;
        }
    }
    private static String decodeRType(String bits){
        String rs = regName(bits.substring(6, 11));
        String rt = regName(bits.substring(11, 16));
        String rd = regName(bits.substring(16, 21));
        String shamt = bits.substring(21, 26);
        String funct = bits.substring(26);

        switch (funct){
            case "100000": {
                if (rt.equals("$zero")){
                    return "move " + rd + ", " + rs;
                }
                return "add " + rd + ", " + rs + ", " + rt;
            }
            case "100010": return "sub " + rd + ", " + rs + ", " + rt;

            case "001000": return "jr " + rs;

            case "001100": return "syscall";

            case "000000": {
                if (bits.equals("00000000000000000000000000000000")) return "nop";
                int sa = Integer.parseInt(shamt, 2);
                return "sll " + rd + ", " + rt + ", " + sa;
            }
            case "000010": {
                int sa = Integer.parseInt(shamt, 2);
                return "sr1 " + rd + ", " + rt + ", " + sa;
            }

            case "100100": return "and " + rd + ", " + rs + ", " + rt;
            case "100101": return "or " + rd + ", " + rs + ", " + rt;
            case "101010": return "slt " + rd + ", " + rs + ", " + rt;

            default:
                return "# unknown function " + funct + " : " + bits;
        }
    }

    private static int signExtend16(String bits16){
        int val = Integer.parseInt(bits16, 2);
        if (bits16.charAt(0) == '1'){
            val -= (1 << 16);
        }
        return val;
    }

    private static String regName(String bits5){
        int n = Integer.parseInt(bits5, 2);
        switch (n){
            case 0: return "$zero";
            case 1: return "$at";
            case 2: return "$v0";
            case 3: return "$v1";
            case 4: return "$a0";
            case 5: return "$a1";
            case 6: return "$a2";
            case 7: return "$a3";
            case 8: return "$t0";
            case 9: return "$t1";
            case 10: return "$t2";
            case 11: return "$t3";
            case 12: return "$t4";
            case 13: return "$t5";
            case 14: return "$t6";
            case 15: return "$t7";
            case 16: return "$s0";
            case 17: return "$s1";
            case 18: return "$s2";
            case 19: return "$s3";
            case 20: return "$s4";
            case 21: return "$s5";
            case 22: return "$s6";
            case 23: return "$s7";
            case 24: return "$t8";
            case 25: return "$t9";
            case 28: return "$gp";
            case 29: return "$sp";
            case 30: return "$fp";
            case 31: return "$ra";
            default: return "$" + n;
        }
    }

    private static void writeOutput(File outputFile, String[] outputLines) {
        try {
            Files.write(outputFile.toPath(), String.join("\n", outputLines).getBytes(StandardCharsets.UTF_8));
            System.out.print("Output written to; " + outputFile.getAbsolutePath());
        } catch (IOException e) {
            System.out.println("Error writing file: " + e.getMessage());
        }
    }

    private static File getAsmOutputFile(File inputFile) {
        String outputFileName = inputFile.getName().replace(".mhc", ".asm");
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