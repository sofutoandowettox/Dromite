package org.chromium.chrome.browser.expressive;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class ListTextTest {
    private static InputStream input(String data){
        return new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8));
    }
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        String raw="https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/privacy.txt";
        check(ListText.raw("https://github.com/uBlockOrigin/uAssets/blob/master/filters/privacy.txt").equals(raw));
        check(ListText.raw(raw).equals(raw));
        for(String invalid:new String[]{"http://github.com/a/b/blob/main/list.txt","https://github.com.evil.invalid/a/b/blob/main/list.txt","https://github.com/a/b/blob/../list.txt",raw+"?token=example","https://github.com@other.invalid/a/b/blob/main/a"}){
            try{ListText.raw(invalid);throw new AssertionError();}catch(IllegalArgumentException expected){}
        }
        ListText list=new ListText();
        list.read(input("! header\nexample.org\n||example.org^\n@@||other.invalid^$script\n!#if ext_ublock\n||conditional.invalid^\n!#endif\nfoo##.ad\n"));
        check(list.rules.size()==2 && list.rules.contains("||example.org^") && list.skipped==2);
        for(String bad:new String[]{"<html>no</html>","! only a comment","foo##.cosmetic","!#if ext\n||conditional.invalid^","a".repeat(4*ListText.LIMIT+1)}){
            try{new ListText().read(input(bad));throw new AssertionError();}catch(IOException expected){}
        }
        for(String path:args){
            ListText sample=new ListText();
            try(InputStream in=new FileInputStream(path)){sample.read(in);}
            check(!sample.rules.isEmpty());
            System.out.printf("%s: %d unique lines, %d skipped%n",path,sample.rules.size(),sample.skipped);
        }
        System.out.println("List checks passed");
    }
}
