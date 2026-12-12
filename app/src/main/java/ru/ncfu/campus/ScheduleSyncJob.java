package ru.ncfu.campus;

import android.app.job.*;
import android.content.*;
import java.util.*;
import java.util.concurrent.*;
import ru.ncfu.campus.core.*;

/** Periodically refreshes public schedule and authenticated academic snapshots. */
public final class ScheduleSyncJob extends JobService {
    private static final int JOB_ID=0x4e434655,JOB_NOW=0x4e434656;private static final long PERIOD=6L*60L*60L*1000L;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    static void ensure(Context context){SessionCache cache=new SessionCache(context);if((cache.scheduleGroupId()==0||cache.scheduleGroup().isEmpty())&&!cache.hasAccount())return;JobScheduler jobs=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);JobInfo info=new JobInfo.Builder(JOB_ID,new ComponentName(context,ScheduleSyncJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(PERIOD).build();jobs.schedule(info);}
    static void refreshNow(Context context){JobScheduler jobs=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);JobInfo info=new JobInfo.Builder(JOB_NOW,new ComponentName(context,ScheduleSyncJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(1_000).build();jobs.schedule(info);}
    static void cancel(Context context){JobScheduler jobs=(JobScheduler)context.getSystemService(Context.JOB_SCHEDULER_SERVICE);jobs.cancel(JOB_ID);jobs.cancel(JOB_NOW);}
    @Override public boolean onStartJob(JobParameters params){worker.execute(()->sync(params));return true;}
    private void sync(JobParameters params){boolean retry=false;SessionCache cache=new SessionCache(this);EcampusApi api=new EcampusApi(new JdkHttpTransport(15_000,45_000));try{syncSchedule(cache,api);}catch(Exception e){retry=true;}try{syncAcademic(cache,api);}catch(EcampusException e){if(e.kind()==EcampusException.Kind.SESSION_EXPIRED)cache.expireSession();else retry=true;}catch(Exception e){retry=true;}jobFinished(params,retry);}
    private void syncSchedule(SessionCache cache,EcampusApi api)throws Exception{long id=cache.scheduleGroupId();String group=cache.scheduleGroup();if(id==0||group.isEmpty())return;Calendar now=Calendar.getInstance(TimeZone.getTimeZone("Europe/Moscow"));for(Calendar monday:ScheduleCacheWindow.mondays(now)){int week=monday.get(Calendar.WEEK_OF_YEAR);String saved=cache.schedule(group,week);ScheduleWeek fresh=api.getScheduleWeek(id,group,monday);List<String> changes=new ArrayList<>();if(!saved.isEmpty())try{changes=ScheduleChanges.detect(api.parseCachedSchedule(id,group,week,saved),fresh);}catch(Exception ignored){}cache.saveScheduleUpdate(group,week,fresh.sourceJson(),changes);}}
    private void syncAcademic(SessionCache cache,EcampusApi api)throws Exception{String cookies=cache.cookies();if(cookies.isEmpty()||cache.guestMode())return;api.restoreSession(cookies);StudiesSnapshot studies=api.getStudies();cache.save(api.exportSession(),studies.viewModelJson());for(Enrollment enrollment:studies.enrollments())for(AcademicTerm term:enrollment.terms()){String json=api.getCoursesPayload(enrollment.studentId(),term.id());if(!json.equals(cache.courses(enrollment.studentId(),term.id())))cache.saveCourses(enrollment.studentId(),term.id(),json);}for(String request:cache.lessonRequests()){String[] parts=request.split(":",2);if(parts.length!=2)continue;try{long studentId=Long.parseLong(parts[0]),lessonTypeId=Long.parseLong(parts[1]);String json=api.getLessonsPayload(lessonTypeId,studentId);if(!json.equals(cache.lessons(studentId,lessonTypeId)))cache.saveLessons(studentId,lessonTypeId,json);}catch(NumberFormatException ignored){}}String gradebook=api.getGradebookPayload();if(!gradebook.equals(cache.gradebook()))cache.saveGradebook(gradebook);List<ProfileEducation> profiles=api.getProfile();if(!profiles.isEmpty()){Enrollment selected=AcademicSelection.enrollment(studies.enrollments(),cache.academicStudentId());ProfileEducation current=profiles.get(0);for(ProfileEducation profile:profiles)if(selected!=null&&AcademicSelection.sameProgramName(profile.specialty(),selected.name())){current=profile;break;}cache.saveStudentCard(current);}try{cache.saveProfilePhoto(api.getUserPicture());}catch(Exception ignored){}}
    @Override public boolean onStopJob(JobParameters params){return true;}
    @Override public void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
