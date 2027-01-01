package com.ifxhelper.nexus;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.CharacterCodingException;

/** Bounded Android text-chat adapter. Does not authorize tools or claim factual verification. */
final class RuntimePolicy {
    static final int CONTEXT = 4096, OUTPUT = 0, MAX_INPUT_BYTES = 12000;
    static final long STORAGE_RESERVE_BYTES = 64L * 1024 * 1024;
    static boolean canStore(long expected,long available){return available>STORAGE_RESERVE_BYTES&&(expected<0||expected<=available-STORAGE_RESERVE_BYTES);}
    static final String SYSTEM = "You are NEXUS, an offline assistant. Reply in the user's language (Malay Malaysia for Malay). " +
        "Match the user's requested level of detail and finish your sentences. Use prior context. Distinguish facts from uncertainty. " +
        "Do not claim tool access, file reading or tests you did not perform. No network or executable tools.";
    static byte[] utf8(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    static String strict(byte[] b, int offset) throws CharacterCodingException {
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b,offset,b.length-offset)).toString();
    }
    record Result(String text, int inputTokens, int generated, boolean limited) {}
    static Result decode(byte[] result) throws CharacterCodingException {
        if (result == null || result.length < 12) throw new IllegalArgumentException("INVALID_RESULT");
        ByteBuffer b = ByteBuffer.wrap(result); int input=b.getInt(), output=b.getInt(), finish=b.getInt();
        if (input <= 0 || input >= CONTEXT || output < 0 || output >= CONTEXT-input || (finish != 0 && finish != 1)) throw new IllegalArgumentException("INVALID_COUNTERS");
        String s=strict(result,12).strip();
        if (s.isEmpty() || s.codePoints().noneMatch(Character::isLetterOrDigit)) throw new IllegalArgumentException("EMPTY_OUTPUT");
        return new Result(s,input,output,finish==1);
    }
    static boolean probePassed(Result r) { return r != null && !r.limited() && r.text().strip().equals("OK"); }
    static boolean ggufMagic(byte[] b) { return b != null && b.length>=4 && b[0]=='G' && b[1]=='G' && b[2]=='U' && b[3]=='F'; }
    static boolean modelFits(long bytes,long available) { return bytes>0 && available>768L*1024*1024 && bytes<=available-768L*1024*1024; }
}
