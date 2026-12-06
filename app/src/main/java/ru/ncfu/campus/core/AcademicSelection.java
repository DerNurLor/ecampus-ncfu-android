package ru.ncfu.campus.core;

import java.util.List;
import java.util.Locale;
import java.util.Calendar;

/** Pure helpers that keep academic records scoped to one education and term. */
public final class AcademicSelection {
    private AcademicSelection() {}

    public static Enrollment enrollment(List<Enrollment> values,long studentId){
        if(values==null||values.isEmpty())return null;
        for(Enrollment value:values)if(value.studentId()==studentId)return value;
        return values.get(0);
    }

    public static AcademicTerm term(Enrollment enrollment,long termId){
        if(enrollment==null||enrollment.terms().isEmpty())return null;
        for(AcademicTerm value:enrollment.terms())if(value.id()==termId)return value;
        Calendar now=Calendar.getInstance();
        return currentTerm(enrollment,now.get(Calendar.YEAR),now.get(Calendar.MONTH)+1);
    }

    public static AcademicTerm currentTerm(Enrollment enrollment,int year,int month){
        if(enrollment==null||enrollment.terms().isEmpty())return null;
        int academicStart=month>=9?year:year-1;
        boolean oddSemester=month==1||month>=9;
        AcademicTerm yearFallback=null;
        for(AcademicTerm value:enrollment.terms()){
            if(!matchesAcademicYear(value.academicYear(),academicStart))continue;
            yearFallback=value;
            int semester=integer(value.name());
            if(semester>0&&((semester&1)==1)==oddSemester)return value;
        }
        if(yearFallback!=null)return yearFallback;
        return enrollment.terms().get(enrollment.terms().size()-1);
    }

    public static AcademicTerm termForCourse(Enrollment enrollment,int course,int month){
        if(enrollment==null||enrollment.terms().isEmpty())return null;
        int semester=course*2-(month==1||month>=9?1:0);
        for(AcademicTerm value:enrollment.terms())if(integer(value.name())==semester)return value;
        return enrollment.terms().get(enrollment.terms().size()-1);
    }

    public static GradebookSnapshot.Education education(GradebookSnapshot snapshot,long studentId){
        for(GradebookSnapshot.Education value:snapshot.educations())if(value.educationId()==studentId)return value;
        return snapshot.educations().size()==1?snapshot.educations().get(0):null;
    }

    public static boolean sameYear(String left,String right){return clean(left).equalsIgnoreCase(clean(right));}

    public static boolean sameTerm(String left,String right){
        String a=number(left),b=number(right);
        return !a.isEmpty()&&!b.isEmpty()?a.equals(b):clean(left).equalsIgnoreCase(clean(right));
    }

    public static boolean matchesQuery(String value,String query){
        String q=query==null?"":query.trim().toLowerCase(new Locale("ru"));
        return q.isEmpty()||(value!=null&&value.toLowerCase(new Locale("ru")).contains(q));
    }

    public static boolean sameProgramName(String left,String right){
        String a=programName(left),b=programName(right);
        return !a.isEmpty()&&!b.isEmpty()&&(a.equals(b)||a.contains(b)||b.contains(a));
    }

    public static Integer courseNumber(String value){int result=integer(value);return result>0?result:null;}

    private static String clean(String value){return value==null?"":value.replace(" ","").trim();}
    private static String number(String value){if(value==null)return "";java.util.regex.Matcher matcher=java.util.regex.Pattern.compile("\\d+").matcher(value);return matcher.find()?matcher.group():"";}
    private static int integer(String value){try{return Integer.parseInt(number(value));}catch(Exception ignored){return 0;}}
    private static boolean matchesAcademicYear(String value,int start){if(value==null)return false;java.util.regex.Matcher matcher=java.util.regex.Pattern.compile("(?:19|20)\\d{2}").matcher(value);if(!matcher.find())return false;int first=Integer.parseInt(matcher.group());if(first==start)return true;return first==start+1&&value.indexOf(String.valueOf(start))>=0;}
    private static String programName(String value){return value==null?"":value.toLowerCase(new Locale("ru")).replace('ё','е').replaceAll("[^\\p{L}\\p{N}]","");}
}
