package io.github.cisey.exifname;

import java.text.Normalizer;
import java.util.*;

final class Names {
    private Names() {}
    static String key(String name) {
        return Normalizer.normalize(name,Normalizer.Form.NFKC).toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
    }
    static boolean validStem(String name) {
        if(name==null || name.isEmpty() || name.codePointCount(0,name.length())>80 || name.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>240 ||
            !name.equals(name.trim()) || Character.isWhitespace(name.codePointAt(0)) || Character.isWhitespace(name.codePointBefore(name.length())) || name.startsWith(".") || name.endsWith(".") ||
            name.contains("/") || name.contains("\\") || name.contains(":") || name.contains("*") ||
            name.contains("?") || name.contains("\"") || name.contains("<") || name.contains(">") || name.contains("|")) return false;
        for(int i=0;i<name.length();) {
            int c=name.codePointAt(i);i+=Character.charCount(c);
            int t=Character.getType(c);
            if(Character.isISOControl(c)||t==Character.FORMAT||t==Character.SURROGATE||
                t==Character.LINE_SEPARATOR||t==Character.PARAGRAPH_SEPARATOR) return false;
        }
        String folded=key(name);
        for(char c: new char[]{'/', '\\', ':', '*', '?', '"', '<', '>', '|'}) if(folded.indexOf(c)>=0)return false;
        if(folded.startsWith(".")||folded.endsWith(".")||!folded.equals(folded.trim()))return false;
        String normalized=folded.split("\\.",2)[0];
        return !normalized.matches("con|prn|aux|nul|com[1-9¹²³]|lpt[1-9¹²³]");
    }
    static String originalStem(String name,int index) {
        int dot=name.lastIndexOf('.');
        String stem=(dot>0?name.substring(0,dot):name)+"_clean";
        return validStem(stem)?stem:String.format(Locale.ROOT,"photo_%03d",index);
    }
    static String sequence(String prefix,int index){
        return prefix+String.format(Locale.ROOT,"_%03d",index);
    }
    static String random() {
        return "photo_"+UUID.randomUUID().toString().replace("-","");
    }
    static void validateAll(List<String> stems,List<String> extensions) {
        if(stems.size()!=extensions.size() || stems.isEmpty()) throw new IllegalArgumentException("No files to save.");
        Set<String> used=new HashSet<>();
        for(int i=0;i<stems.size();i++) {
            String name=stems.get(i),ext=extensions.get(i);
            if(!validStem(name) || !("jpg".equals(ext)||"png".equals(ext)))
                throw new IllegalArgumentException("Invalid or unsupported filename at row "+(i+1));
            if(!used.add(key(name+"."+ext)))
                throw new IllegalArgumentException("Duplicate output filename at row "+(i+1));
        }
    }
}
