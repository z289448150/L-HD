package com.github.avbox.osc.util;
import java.util.*;
/**
 * Pure-Java certificate normalisation. Intentionally free of Android APIs so the exact
 * production logic can be exercised by JVM unit tests.
 *
 * - us()/tw() keep the original region-specific rendering when that region has real data.
 * - globalLevel() maps ANY real TMDB certification (US/TW/HK/SG/GB/AU/JP/KR/... ) onto
 *   the five global age bands. This is an age-band equivalence, never a fabricated rating:
 *   every band still comes from a certification that TMDB actually returned.
 * - infer() is the last resort for titles with NO certification anywhere; it only uses
 *   TMDB's adult flag and genre ids and is explicitly rendered as a "参考" band.
 */
public final class AgeCert {
 public static final String[] BAND_AGE={"0+","6+","12+","15+","18+"};
 public static final String[] BAND_NAME={"普遍級","保護級","輔12級","輔15級","限制級"};
 public static final String[] BAND_ARGB={"ff2e9e5b","ff2e6fd8","ffe0a92b","ffe07a20","ffcc3138"};
 private static final Map<String,Integer> EXACT=new HashMap<String,Integer>();
 static{
  // US motion picture / TV
  add("G",0);add("PG",1);add("PG-13",2);add("R",3);add("NC-17",4);
  add("TV-Y",0);add("TV-Y7",1);add("TV-G",0);add("TV-PG",1);add("TV-14",2);add("TV-MA",4);
  // TW / HK / SG / MY / CN
  add("0+",0);add("6+",1);add("12+",2);add("15+",3);add("18+",4);
  add("普遍級",0);add("保護級",1);add("輔12級",2);add("輔15級",3);add("限制級",4);
  add("I",0);add("IIA",2);add("IIB",3);add("III",4);
  add("PG13",2);add("NC16",3);add("M18",4);add("R21",4);
  add("P13",2);add("18PA",4);add("18PL",4);add("18SG",4);add("18SX",4);
  add("U",0);add("UA",2);add("A",4);       // IN / MX / ZA (A is ambiguous, see below)
  add("SU",0);add("13+",2);add("17+",3);add("21+",4);
  // GB / IE / AU / NZ / CA
  add("12A",2);add("15A",3);add("R18",4);add("X18+",4);add("MA15+",3);add("RP13",2);
  add("14A",2);add("18A",3);add("E",0);add("M",2);
  // JP / KR / TH / PH / ID / VN
  add("PG12",2);add("R15+",3);add("R18+",4);add("ALL",0);add("SAM13",2);add("SAM16",3);add("SAM18",4);
  add("R-13",2);add("R-16",3);add("R-18",4);add("C13",2);add("C16",3);add("C18",4);
  // FR / PT / CH / ES / IT / NL / Nordics / BR / MX / AR / CL / GR / IL / TR / RU / ZA
  add("TP",0);add("-10",1);add("-12",2);add("-16",3);add("-18",4);
  add("M/4",0);add("M/6",1);add("M/12",2);add("M/14",2);add("M/16",3);add("M/18",4);
  add("ATP",0);add("TE",0);add("L",0);add("B",1);add("B15",3);add("C",4);add("D",4);
  add("K",0);add("K12",2);add("K15",3);add("K18",4);
  add("T",0);add("AL",0);add("K-7",1);add("K-11",2);add("K-15",3);add("K-18",4);
  add("XXX",4);add("ADULT",4);add("NR",-1);add("UR",-1);add("UNRATED",-1);add("NOT RATED",-1);
 }
 private static void add(String k,int lvl){EXACT.put(k,lvl);}
 public static String[] band(int lvl){
  if(lvl<0||lvl>=BAND_AGE.length)return null;
  return new String[]{BAND_AGE[lvl],BAND_NAME[lvl],BAND_ARGB[lvl]};
 }
 public static String us(String raw,boolean tv){
  if(raw==null)return null;
  String s=raw.trim().toUpperCase(Locale.US).replace(" ","");
  String[] ok=tv?new String[]{"TV-Y7","TV-Y","TV-G","TV-PG","TV-14","TV-MA"}
                :new String[]{"G","PG","PG-13","R","NC-17"};
  for(String x:ok)if(x.equals(s))return x;
  return null;
 }
 /** @return {age, traditional name, ARGB hex} or null when the region has no valid data. */
 public static String[] tw(String raw){
  if(raw==null)return null;
  String s=raw.trim();
  if(s.matches("0|6|12|15|18"))s+="+";
  if(s.equals("R"))s="18+";
  if(s.contains("普遍")||s.contains("0+")||s.equals("G"))return t("0+","普遍級","ff2e9e5b");
  if(s.contains("保護")||s.contains("保护")||s.contains("6+")||s.equals("P"))return t("6+","保護級","ff2e6fd8");
  if(s.contains("輔12")||s.contains("辅12")||s.contains("12+"))return t("12+","輔12級","ffe0a92b");
  if(s.contains("輔15")||s.contains("辅15")||s.contains("15+"))return t("15+","輔15級","ffe07a20");
  if(s.contains("限制")||s.contains("18+"))return t("18+","限制級","ffcc3138");
  return null;
 }
 private static String[] t(String age,String name,String argb){return new String[]{age,name,argb};}

 /** Map a real certification from ANY region onto the five global age bands, or -1 if unknown. */
 public static int globalLevel(String raw,String iso,boolean tv){
  if(raw==null)return -1;
  String s=raw.trim().toUpperCase(Locale.US).replace(" ","").replace("　","");
  if(s.isEmpty())return -1;
  // "A" means all-ages in MX/ZA but Adults-only in IN; resolve by region.
  if(s.equals("A"))return ("IN".equals(iso)||"IN".equalsIgnoreCase(iso))?4:0;
  Integer hit=EXACT.get(s);
  if(hit!=null)return hit;
  // Numeric age certificates: "12", "12+", "16+", "7", "0", "18"
  String num=s.replaceAll("[^0-9].*$","");
  if(num.isEmpty()){
   String m=s.replaceAll("^[^0-9]*([0-9]{1,2}).*$","$1");
   if(!m.equals(s))num=m;
  }
  if(!num.isEmpty()){
   int n;
   try{n=Integer.parseInt(num);}catch(Exception e){n=-1;}
   if(n>=0)return n<=5?0:(n<=11?1:(n<=14?2:(n<=17?3:4)));
  }
  // Loose text fallbacks for less common schemes.
  if(s.contains("18")||s.contains("ADULT")||s.contains("XXX")||s.startsWith("R"))return 4;
  if(s.contains("16")||s.contains("15"))return 3;
  if(s.contains("14")||s.contains("13")||s.contains("12"))return 2;
  if(s.contains("PG")||s.contains("7")||s.contains("6"))return 1;
  if(s.startsWith("G")||s.startsWith("U")||s.startsWith("T")||s.startsWith("L")||s.equals("ALL"))return 0;
  return -1;
 }
 /** Preference order when several regions have real data (Chinese-language regions first). */
 public static int regionRank(String iso){
  if(iso==null)return 50;
  String s=iso.toUpperCase(Locale.US);
  if(s.equals("TW"))return 0;if(s.equals("HK"))return 1;if(s.equals("SG"))return 2;
  if(s.equals("US"))return 3;if(s.equals("GB"))return 4;if(s.equals("AU"))return 5;
  if(s.equals("CA"))return 6;if(s.equals("JP"))return 7;if(s.equals("KR"))return 8;
  if(s.equals("CN"))return 9;if(s.equals("FR"))return 10;if(s.equals("DE"))return 11;
  if(s.equals("NZ"))return 12;if(s.equals("IN"))return 13;if(s.equals("BR"))return 14;
  return 40;
 }
 /**
  * Conservative last resort when TMDB has NO certification anywhere. Uses only the
  * official adult flag and TMDB genre ids; never claims to be a regional certificate.
  * @return band 0..4, or -1 when there is not even enough metadata.
  */
 public static int infer(boolean adult,int[] genreIds){
  if(adult)return 4;
  if(genreIds==null||genreIds.length==0)return -1;
  int max=-1;
  for(int id:genreIds){
   int l;
   switch(id){
    case 10762: l=0;break;
    case 10751: case 10764: case 10767: l=1;break;                 // Animation / Family / Kids
    case 35: case 18: case 10749: case 99: case 10402: case 36: l=1;break; // Comedy/Drama/Romance/Doc/Music/History
    case 28: case 12: case 14: case 878: case 10759: case 10765: case 10752: case 37: case 80: case 9648: case 53: case 10768: l=2;break;
    case 27: l=3;break;                                          // Horror
    default: continue;
   }
   if(l>max)max=l;
  }
  return max==0?0:max;
 }
}
