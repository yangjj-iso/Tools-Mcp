package com.example.tools.mcp.builtin.encoding;

import java.util.HashMap;
import java.util.Map;

/** International Morse code mapping table. */
final class MorseTable {

    private static final Map<Character, String> TO_MORSE = new HashMap<>();
    private static final Map<String, Character> FROM_MORSE = new HashMap<>();

    static {
        register('A', ".-");
        register('B', "-...");
        register('C', "-.-.");
        register('D', "-..");
        register('E', ".");
        register('F', "..-.");
        register('G', "--.");
        register('H', "....");
        register('I', "..");
        register('J', ".---");
        register('K', "-.-");
        register('L', ".-..");
        register('M', "--");
        register('N', "-.");
        register('O', "---");
        register('P', ".--.");
        register('Q', "--.-");
        register('R', ".-.");
        register('S', "...");
        register('T', "-");
        register('U', "..-");
        register('V', "...-");
        register('W', ".--");
        register('X', "-..-");
        register('Y', "-.--");
        register('Z', "--..");
        register('0', "-----");
        register('1', ".----");
        register('2', "..---");
        register('3', "...--");
        register('4', "....-");
        register('5', ".....");
        register('6', "-....");
        register('7', "--...");
        register('8', "---..");
        register('9', "----.");
        register('.', ".-.-.-");
        register(',', "--..--");
        register('?', "..--..");
        register('!', "-.-.--");
        register('-', "-....-");
        register('/', "-..-.");
        register(':', "---...");
        register(';', "-.-.-.");
        register('=', "-...-");
        register('+', ".-.-.");
        register('"', ".-..-.");
        register('@', ".--.-.");
        register('\'', ".----.");
        register('(', "-.--.");
        register(')', "-.--.-");
    }

    private MorseTable() {
    }

    private static void register(char letter, String code) {
        TO_MORSE.put(letter, code);
        FROM_MORSE.put(code, letter);
    }

    static String toMorse(char letter) {
        return TO_MORSE.get(letter);
    }

    static Character fromMorse(String code) {
        return FROM_MORSE.get(code);
    }
}
