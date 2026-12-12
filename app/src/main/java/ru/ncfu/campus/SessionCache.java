package ru.ncfu.campus;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;
import ru.ncfu.campus.core.ProfileEducation;

/** Private encrypted cache for the eCampus session and offline snapshots. */
final class SessionCache {
    static final class ReminderData {final int id;final long trigger;final String title,detail,event;ReminderData(int id,long trigger,String title,String detail,String event){this.id=id;this.trigger=trigger;this.title=title;this.detail=detail;this.event=event;}}
    static final class StudentCardData {
        final String fullName,specialty,entranceYear,course,studyPeriod,studyForm,educationLevel,institute,department;
        StudentCardData(String fullName,String specialty,String entranceYear,String course,String studyPeriod,String studyForm,String educationLevel,String institute,String department){this.fullName=fullName;this.specialty=specialty;this.entranceYear=entranceYear;this.course=course;this.studyPeriod=studyPeriod;this.studyForm=studyForm;this.educationLevel=educationLevel;this.institute=institute;this.department=department;}
        boolean empty(){return fullName.isEmpty()&&specialty.isEmpty();}
    }
    private static final String PREFS = "ecampus_cache";
    private static final String KEY_ALIAS = "ecampus_session_key";
    // Match the proven backend session window; the server remains authoritative.
    private static final long SESSION_TTL = 3L * 60L * 60L * 1000L;
    private final SharedPreferences prefs;
    private final Context context;
    SessionCache(Context context) { this.context = context.getApplicationContext(); prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    void save(String cookies, String studiesJson) {
        prefs.edit().putString("cookies", encrypt(cookies)).putString("studies", encrypt(studiesJson))
                .putLong("expires", System.currentTimeMillis() + SESSION_TTL).apply();
        CampusWidgets.refresh(context);
    }
    void saveCredentials(String login,String password){prefs.edit().putString("login",encrypt(login)).putString("password",encrypt(password)).apply();}
    String login(){return decrypt(prefs.getString("login",""));}
    String password(){return decrypt(prefs.getString("password",""));}
    boolean hasCredentials(){return !login().isEmpty()&&!password().isEmpty();}
    String cookies() { return decrypt(prefs.getString("cookies", "")); }
    boolean hasWidgetAccount() { return !guestMode() && !prefs.getString("studies", "").isEmpty(); }
    String studies() { return decrypt(prefs.getString("studies", "")); }
    void saveCourses(long studentId,long termId,String json){prefs.edit().putString(coursesKey(studentId,termId),encrypt(json)).apply();CampusWidgets.refresh(context);}
    String courses(long studentId,long termId){return decrypt(prefs.getString(coursesKey(studentId,termId),""));}
    void saveLessons(long studentId,long lessonTypeId,String json){
        List<String> requests=lessonRequests();String request=studentId+":"+lessonTypeId;if(!requests.contains(request))requests.add(request);
        prefs.edit().putString(lessonsKey(studentId,lessonTypeId),encrypt(json)).putString("lesson_requests",encrypt(android.text.TextUtils.join("\n",requests))).apply();
    }
    String lessons(long studentId,long lessonTypeId){return decrypt(prefs.getString(lessonsKey(studentId,lessonTypeId),""));}
    List<String> lessonRequests(){String saved=decrypt(prefs.getString("lesson_requests",""));if(saved.isEmpty())return new ArrayList<>();return new ArrayList<>(Arrays.asList(saved.split("\\n")));}
    void saveGradebook(String json){prefs.edit().putString("gradebook",encrypt(json)).apply();CampusWidgets.refresh(context);}
    String gradebook(){return decrypt(prefs.getString("gradebook",""));}
    void saveStudentCard(ProfileEducation value){if(value==null)return;try{JSONObject json=new JSONObject();json.put("fullName",value.fullName());json.put("specialty",value.specialty());json.put("entranceYear",value.entranceYear());json.put("course",value.course());json.put("studyPeriod",value.studyPeriod());json.put("studyForm",value.studyForm());json.put("educationLevel",value.educationLevel());json.put("institute",value.institute());json.put("department",value.department());prefs.edit().putString("student_card",encrypt(json.toString())).apply();CampusWidgets.refresh(context);}catch(Exception ignored){}}
    StudentCardData studentCard(){String value=decrypt(prefs.getString("student_card",""));if(value.isEmpty())return null;try{JSONObject json=new JSONObject(value);return new StudentCardData(json.optString("fullName"),json.optString("specialty"),json.optString("entranceYear"),json.optString("course"),json.optString("studyPeriod"),json.optString("studyForm"),json.optString("educationLevel"),json.optString("institute"),json.optString("department"));}catch(Exception ignored){return null;}}
    void saveProfilePhoto(byte[] value){if(value==null||value.length==0)return;prefs.edit().putString("profile_photo",encrypt(Base64.encodeToString(value,Base64.NO_WRAP))).apply();}
    byte[] profilePhoto(){String value=decrypt(prefs.getString("profile_photo",""));if(value.isEmpty())return new byte[0];try{return Base64.decode(value,Base64.NO_WRAP);}catch(IllegalArgumentException ignored){return new byte[0];}}
    boolean hasAccount(){return !studies().isEmpty()||scheduleGroupId()!=0;}
    void setGuestMode(boolean value){prefs.edit().putBoolean("guest_mode",value).apply();if(value)CampusWidgets.clearPersonal(context);else CampusWidgets.refresh(context);}
    boolean guestMode(){return prefs.getBoolean("guest_mode",false);}
    void saveAcademicSelection(long studentId,long termId,int tab){prefs.edit().putLong("academic_student_id",studentId).putLong("academic_term_id",termId).putInt("academic_tab",tab).apply();CampusWidgets.refresh(context);}
    long academicStudentId(){return prefs.getLong("academic_student_id",0);}
    long academicTermId(){return prefs.getLong("academic_term_id",0);}
    int academicTab(){return prefs.getInt("academic_tab",0);}
    boolean needsCurrentAcademicDefault(){if(prefs.getBoolean("academic_current_default_v1",false))return false;prefs.edit().putBoolean("academic_current_default_v1",true).apply();return true;}
    boolean needsAccurateAcademicDefault(){return !prefs.getBoolean("academic_current_default_v3",false);}
    void markAccurateAcademicDefault(){prefs.edit().putBoolean("academic_current_default_v3",true).apply();}
    void requestAccurateAcademicDefault(){prefs.edit().remove("academic_current_default_v3").apply();}
    void saveScheduleView(int view){prefs.edit().putInt("schedule_view",view).apply();}
    int scheduleView(){return prefs.getInt("schedule_view",0);}
    void expireSession(){prefs.edit().remove("cookies").remove("expires").apply();}
    void saveSchedule(String value) { prefs.edit().putString("schedule", encrypt(value)).apply(); }
    String schedule() { return decrypt(prefs.getString("schedule", "")); }
    synchronized void saveScheduleUpdate(String group,int week,String value,List<String> additions){
        SharedPreferences.Editor edit=prefs.edit().putString(scheduleKey(group,week),encrypt(value))
                .putLong(scheduleKey(group,week)+"_saved_at",System.currentTimeMillis());
        if(additions!=null&&!additions.isEmpty()){
            List<String> values=events();
            for(String addition:additions)if(!values.contains(addition))values.add(0,addition.replace('\n',' '));
            while(values.size()>50)values.remove(values.size()-1);
            edit.putString("activity_events",encrypt(android.text.TextUtils.join("\n",values)));
        }
        edit.apply();
        CampusWidgets.refresh(context);
    }
    long scheduleStoredAt(String group,int week){return prefs.getLong(scheduleKey(group,week)+"_saved_at",0);}
    String schedule(String group,int week){return decrypt(prefs.getString(scheduleKey(group,week),""));}
    void saveScheduleGroup(String group){prefs.edit().putString("ecampus_schedule_group",encrypt(group)).apply();CampusWidgets.refresh(context);}
    String scheduleGroup(){return decrypt(prefs.getString("ecampus_schedule_group",""));}
    void saveScheduleGroupId(long id){prefs.edit().putLong("ecampus_schedule_group_id",id).apply();}
    long scheduleGroupId(){return prefs.getLong("ecampus_schedule_group_id",0);}
    List<String> tasks(){String saved=decrypt(prefs.getString("local_tasks",""));if(saved.isEmpty())return new ArrayList<>();return new ArrayList<>(Arrays.asList(saved.split("\\n",-1)));}
    void addTask(String task){List<String> values=tasks();values.add(task.replace('\n',' '));saveTasks(values);}
    void removeTask(String task){List<String> values=tasks();values.remove(task);saveTasks(values);}
    private void saveTasks(List<String> values){prefs.edit().putString("local_tasks",encrypt(android.text.TextUtils.join("\n",values))).apply();}
    List<String> events(){String saved=decrypt(prefs.getString("activity_events",""));if(saved.isEmpty())return new ArrayList<>();return new ArrayList<>(Arrays.asList(saved.split("\\n",-1)));}
    void addEvents(List<String> additions){if(additions.isEmpty())return;List<String> values=events();for(String value:additions)if(!values.contains(value))values.add(0,value.replace('\n',' '));while(values.size()>50)values.remove(values.size()-1);prefs.edit().putString("activity_events",encrypt(android.text.TextUtils.join("\n",values))).apply();}
    List<ReminderData> reminders(){List<ReminderData> out=new ArrayList<>();String saved=decrypt(prefs.getString("scheduled_reminders",""));if(saved.isEmpty())return out;for(String line:saved.split("\n")){String[] p=line.split("\u001f",5);try{if(p.length==5)out.add(new ReminderData(Integer.parseInt(p[0]),Long.parseLong(p[1]),p[2],p[3],p[4]));}catch(NumberFormatException ignored){}}return out;}
    void addReminder(ReminderData value){List<ReminderData> values=reminders();removeReminderFrom(values,value.id);values.add(value);saveReminders(values);}
    void removeReminder(int id){List<ReminderData> values=reminders();removeReminderFrom(values,id);saveReminders(values);}
    void saveReminders(List<ReminderData> values){List<String> lines=new ArrayList<>();for(ReminderData v:values)lines.add(v.id+"\u001f"+v.trigger+"\u001f"+clean(v.title)+"\u001f"+clean(v.detail)+"\u001f"+clean(v.event));prefs.edit().putString("scheduled_reminders",encrypt(android.text.TextUtils.join("\n",lines))).apply();CampusWidgets.refresh(context);}
    private void removeReminderFrom(List<ReminderData> values,int id){for(int i=values.size()-1;i>=0;i--)if(values.get(i).id==id)values.remove(i);}
    private String clean(String value){return value==null?"":value.replace('\n',' ').replace('\u001f',' ');}
    void saveWidgetInbox(java.util.List<ru.ncfu.campus.core.CampusNotification> notifications) {
        int unread = 0, chats = 0;
        for (ru.ncfu.campus.core.CampusNotification notification : notifications) if (notification.unread) {
            unread++;
            if (!notification.chatKey.isEmpty()) chats++;
        }
        prefs.edit().putString("widget_inbox_count",encrypt(Integer.toString(unread)))
                .putString("widget_inbox_total",encrypt(Integer.toString(notifications.size())))
                .putString("widget_inbox_chats",encrypt(Integer.toString(chats)))
                .putLong("widget_inbox_time",System.currentTimeMillis()).apply();
        CampusWidgets.refresh(context);
    }
    int widgetUnread() {
        try { return Integer.parseInt(decrypt(prefs.getString("widget_inbox_count",""))); }
        catch (NumberFormatException ignored) { return -1; }
    }
    int widgetInboxTotal() {
        try { return Integer.parseInt(decrypt(prefs.getString("widget_inbox_total",""))); }
        catch (NumberFormatException ignored) { return -1; }
    }
    int widgetInboxChats() {
        try { return Integer.parseInt(decrypt(prefs.getString("widget_inbox_chats",""))); }
        catch (NumberFormatException ignored) { return -1; }
    }
    long widgetInboxTime() { return prefs.getLong("widget_inbox_time",0); }
    int reminderDefault(){return prefs.getInt("reminder_default_minutes",15);}
    void saveReminderDefault(int minutes){prefs.edit().putInt("reminder_default_minutes",minutes).apply();}
    int subjectReminderDefault(String subject){return prefs.getInt(subjectReminderKey(subject),0);}
    void saveSubjectReminderDefault(String subject,int minutes){SharedPreferences.Editor edit=prefs.edit();if(minutes==0)edit.remove(subjectReminderKey(subject));else edit.putInt(subjectReminderKey(subject),minutes);edit.apply();}
    private String subjectReminderKey(String subject){return "reminder_subject_"+Integer.toHexString((subject==null?"":subject).hashCode());}
    private String scheduleKey(String group,int week){return "schedule_"+Integer.toHexString((group==null?"":group).hashCode())+"_"+week;}
    private String coursesKey(long studentId,long termId){return "courses_"+studentId+"_"+termId;}
    private String lessonsKey(long studentId,long lessonTypeId){return "lessons_"+studentId+"_"+lessonTypeId;}
    boolean valid() { return prefs.getLong("expires", 0) > System.currentTimeMillis() && !cookies().isEmpty(); }
    java.util.Set<String> inboxSeen(){return prefs.getStringSet("campus_inbox_seen",null);}
    void saveInboxSeen(java.util.Set<String> seen){prefs.edit().putStringSet("campus_inbox_seen",new java.util.HashSet<>(seen)).apply();}
    void clear() { prefs.edit().clear().apply(); }

    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore"); store.load(null);
        if (!store.containsAlias(KEY_ALIAS)) {
            KeyGenerator generator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
            generator.init(new android.security.keystore.KeyGenParameterSpec.Builder(KEY_ALIAS,
                    android.security.keystore.KeyProperties.PURPOSE_ENCRYPT | android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).build());
            generator.generateKey();
        }
        return ((KeyStore.SecretKeyEntry) store.getEntry(KEY_ALIAS, null)).getSecretKey();
    }
    private String encrypt(String value) {
        if (value == null) return "";
        try { Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = cipher.getIV(), data = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8)), out = new byte[iv.length + data.length];
            System.arraycopy(iv, 0, out, 0, iv.length); System.arraycopy(data, 0, out, iv.length, data.length);
            return Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (Exception e) { return ""; }
    }
    private String decrypt(String value) {
        if (value == null || value.isEmpty()) return "";
        try { byte[] all = Base64.decode(value, Base64.NO_WRAP); byte[] iv = new byte[12]; byte[] data = new byte[all.length - 12];
            System.arraycopy(all, 0, iv, 0, 12); System.arraycopy(all, 12, data, 0, data.length); Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv)); return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
        } catch (Exception e) { return ""; }
    }
}
