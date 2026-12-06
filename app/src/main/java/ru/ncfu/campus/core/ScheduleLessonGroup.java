package ru.ncfu.campus.core;

public final class ScheduleLessonGroup {
    private final long id;
    private final String name;
    private final String subgroup;
    ScheduleLessonGroup(long id,String name,String subgroup){this.id=id;this.name=name;this.subgroup=subgroup==null?"":subgroup.trim();}
    public long id(){return id;}
    public String name(){return name;}
    public String subgroup(){return subgroup;}
    public String subgroupLabel(){return subgroupLabel(subgroup);}
    public static String subgroupLabel(String value){
        if(value==null||value.trim().isEmpty())return "";
        java.util.regex.Matcher numbers=java.util.regex.Pattern.compile("\\d+").matcher(value);
        String only=null;
        while(numbers.find()){
            if(only!=null)return ""; // Several subgroups mean that the lesson is for the whole group.
            only=numbers.group();
        }
        return only==null?value.replace("(","").replace(")","").trim():"Подгруппа "+only;
    }
}
