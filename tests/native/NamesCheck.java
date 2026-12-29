package io.github.cisey.exifname;
import java.util.*;
public final class NamesCheck {
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    static void mustFail(String... stems){
        try{Names.validateAll(Arrays.asList(stems),Collections.nCopies(stems.length,"jpg"));
            throw new AssertionError(Arrays.toString(stems));}catch(IllegalArgumentException expected){}
    }
    public static void main(String[] args){
        for(String bad: new String[]{"","..",".secret","a/b","a\\b","a:b","CON","NUL.txt","lpt9","x\n","a\u202eb","x."," x","x ","a／b","ＣＯＮ","foo\u0000","?", "x".repeat(81)})mustFail(bad);
        mustFail("foo","FOO");mustFail("é","e\u0301");mustFail("Ａ","a");
        Names.validateAll(List.of("foto","foto"),List.of("jpg","png"));
        Names.validateAll(List.of("İstanbul_001","مرحبا","foto-2"),List.of("jpg","jpg","png"));
        require(Names.originalStem("CON.jpg",1).equals("CON_clean"));
        require(Names.originalStem("x/y.jpeg",2).equals("photo_002"));
        require(Names.sequence("trip",3).equals("trip_003"));
        require(!Names.random().equals(Names.random()));
        System.out.println("Filename validation PASS (paths, reserved names, Unicode, duplicate, modes)");
    }
}
