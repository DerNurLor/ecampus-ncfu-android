package ru.ncfu.campus.core;

import java.io.IOException;
import java.net.URI;
import java.net.SocketTimeoutException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;
import java.util.Set;
import java.util.LinkedHashSet;

/**
 * Direct client for eCampus's web contract. No NCFU legacy backend is involved.
 * A single instance owns one cookie session; do not mix CAPTCHA/login calls across instances.
 */
public final class EcampusApi {
    public static final URI BASE_URI = URI.create("https://ecampus.ncfu.ru");
    /** Same browser identity as the working eCampus client in the project backend. */
    public static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private static final URI LOGIN_URI = BASE_URI.resolve("/account/login?returnUrl=%2Faccount");
    private static final URI CAPTCHA_URI = BASE_URI.resolve("/Captcha/Captcha");
    private static final URI STUDIES_URI = BASE_URI.resolve("/studies");

    private final HttpTransport transport;
    private String csrfToken;
    private boolean authenticated;

    public EcampusApi(HttpTransport transport) {
        this.transport = transport;
    }

    public synchronized CaptchaChallenge beginLogin() throws IOException, EcampusException {
        authenticated = false;
        csrfToken = null;
        transport.clearSession();

        try {
            HttpResponse login = execute(new HttpRequest(
                    "GET", LOGIN_URI, Collections.emptyMap(), null));
            requireSuccess(login);
            csrfToken = HtmlPayloadParser.csrfToken(login.bodyUtf8());

            HttpResponse captcha = execute(new HttpRequest("GET", CAPTCHA_URI,
                    Collections.singletonMap("Referer", LOGIN_URI.toString()), null));
            requireSuccess(captcha);
            if (captcha.body().length == 0) {
                throw new EcampusException(EcampusException.Kind.PARSE,
                        "eCampus returned an empty CAPTCHA");
            }
            return new CaptchaChallenge(captcha.body(), captcha.firstHeader("Content-Type"));
        } catch (IOException | EcampusException error) {
            csrfToken = null;
            transport.clearSession();
            throw error;
        }
    }

    public synchronized void login(String login, String password, String captcha)
            throws IOException, EcampusException {
        if (csrfToken == null) {
            throw new EcampusException(EcampusException.Kind.STATE,
                    "Load a fresh CAPTCHA before signing in");
        }
        if (isBlank(login) || isBlank(password) || isBlank(captcha)) {
            throw new EcampusException(EcampusException.Kind.STATE,
                    "Login, password and CAPTCHA are required");
        }

        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("Login", login.trim());
        fields.put("Password", password);
        fields.put("Code", captcha.trim());
        fields.put("RememberMe", "true");
        fields.put("__RequestVerificationToken", csrfToken);

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/x-www-form-urlencoded");
        headers.put("Referer", LOGIN_URI.toString());
        headers.put("Origin", BASE_URI.toString());
        headers.put("Upgrade-Insecure-Requests", "1");
        HttpResponse response = execute(new HttpRequest("POST", LOGIN_URI, headers,
                formEncode(fields).getBytes(StandardCharsets.UTF_8)));
        csrfToken = null;
        requireSuccess(response);
        if (isLoginPage(response)) {
            throw new EcampusException(EcampusException.Kind.AUTHENTICATION,
                    HtmlPayloadParser.loginError(response.bodyUtf8()));
        }
        authenticated = true;
    }

    public synchronized StudiesSnapshot getStudies() throws IOException, EcampusException {
        requireAuthenticated();
        HttpResponse response = execute(new HttpRequest("GET", STUDIES_URI, Collections.emptyMap(), null));
        rejectExpired(response);
        requireSuccess(response);
        String json = HtmlPayloadParser.assignedJsonObject(response.bodyUtf8(), "viewModel");
        return new StudiesSnapshot(json, EcampusDataParser.enrollments(json));
    }

    public synchronized List<Course> getCourses(long studentId, long termId)
            throws IOException, EcampusException {
        return parseCachedCourses(getCoursesPayload(studentId, termId));
    }

    public synchronized String getCoursesPayload(long studentId, long termId)
            throws IOException, EcampusException {
        return postStudiesJson("/studies/GetCourses",
                "{\"studentId\":" + studentId + ",\"termId\":" + termId + "}");
    }

    public List<Course> parseCachedCourses(String json) throws EcampusException {
        return EcampusDataParser.courses(json);
    }

    public synchronized List<Lesson> getLessons(long lessonTypeId, long studentId)
            throws IOException, EcampusException {
        return parseCachedLessons(getLessonsPayload(lessonTypeId, studentId));
    }

    public synchronized String getLessonsPayload(long lessonTypeId, long studentId)
            throws IOException, EcampusException {
        return postStudiesJson("/studies/GetLessons",
                "{\"lessonTypeId\":" + lessonTypeId + ",\"studentId\":" + studentId + "}");
    }

    public List<Lesson> parseCachedLessons(String json) throws EcampusException {
        return EcampusDataParser.lessons(json);
    }

    /** Mirrors the portal's read-only forced-chat request used for lesson attachments. */
    public synchronized List<LessonMaterial> getLessonMaterials(Lesson lesson)
            throws IOException, EcampusException {
        requireAuthenticated();
        if (lesson == null || lesson.kodPr() == 0 || isBlank(lesson.loadId())) return Collections.emptyList();
        Map<String,String> fields = new LinkedHashMap<>();
        fields.put("kod_cont", lesson.loadId());
        fields.put("kod_pr", String.valueOf(lesson.kodPr()));
        String body = postForm("/journal/getchatasync1", fields, "/studies");
        Object parsed = MiniJson.parse(body);
        Map<?,?> root = asMap(parsed);
        String downloadPath = jsonText(firstJson(root, "DownloadUrl", "downloadUrl"));
        if (isBlank(downloadPath)) return Collections.emptyList();
        // Validate the server-provided route before attaching authenticated query parameters.
        internalUri(downloadPath);
        List<LessonMaterial> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Object value : asList(firstJson(root, "Files", "files"))) {
            Map<?,?> item = asMap(value);
            String name = jsonText(firstJson(item, "theme", "Theme", "Name", "name"));
            long fileTypeId = jsonNumber(firstJson(item, "FileTypeId", "fileTypeId"));
            long size = jsonNumber(firstJson(item, "Size", "size", "FileSize", "fileSize"));
            if (name.isEmpty()) name = "Материал занятия";
            String key = name + '\n' + fileTypeId + '\n' + lesson.kodPr() + '\n' + lesson.loadId();
            if (seen.add(key)) result.add(new LessonMaterial(name, size, downloadPath,
                    lesson.kodPr(), lesson.loadId(), fileTypeId));
        }
        return result;
    }

    public synchronized DownloadedFile getLessonMaterial(LessonMaterial material)
            throws IOException, EcampusException {
        requireAuthenticated();
        if (material == null || isBlank(material.downloadPath()))
            throw new EcampusException(EcampusException.Kind.STATE, "Lesson material is missing its download route");
        Map<String,String> query = new LinkedHashMap<>();
        query.put("kod_pr", String.valueOf(material.kodPr()));
        query.put("kod_cont", material.kodCont());
        query.put("FileTypeId", String.valueOf(material.fileTypeId()));
        String separator = material.downloadPath().contains("?") ? "&" : "?";
        URI uri = internalUri(material.downloadPath() + separator + formEncode(query));
        Map<String,String> headers = new LinkedHashMap<>();
        headers.put("Accept", "application/octet-stream,application/pdf,application/zip,*/*;q=0.8");
        headers.put("Referer", STUDIES_URI.toString());
        HttpResponse response = execute(new HttpRequest("GET", uri, headers, null, true));
        rejectExpired(response); requireSuccess(response);
        String contentType = response.firstHeader("Content-Type");
        if (response.body().length == 0 || contentType != null && contentType.toLowerCase(Locale.ROOT).contains("text/html"))
            throw new EcampusException(EcampusException.Kind.PARSE, "eCampus did not return a lesson material file");
        return new DownloadedFile(response.body(), contentType, response.firstHeader("Content-Disposition"));
    }

    public synchronized List<ScheduleInstitute> getScheduleInstitutes() throws IOException,EcampusException {
        String json=HtmlPayloadParser.assignedJsonObject(getPublicPage("/schedule"),"viewModel");
        Map<?,?> root=asMap(MiniJson.parse(json));List<ScheduleInstitute> result=new ArrayList<>();
        for(Object value:asList(root.get("Institutes"))){Map<?,?> item=asMap(value);Object rawId=item.get("Id");Long id=rawId instanceof Number?((Number)rawId).longValue():null;String name=jsonText(item.get("Name"));if(name.isEmpty())name=jsonText(item.get("ShortName"));long branch=jsonNumber(item.get("BranchId"));if(branch==0)branch=1;if(!name.isEmpty())result.add(new ScheduleInstitute(id,name,branch));}
        return result;
    }

    public synchronized ScheduleGroup getMyScheduleGroup() throws IOException,EcampusException {
        String html=getPage("/schedule/my/student");
        String json=HtmlPayloadParser.normalizeEmbeddedJson(HtmlPayloadParser.assignedJsonObject(html,"viewModel"));
        return EcampusScheduleParser.studentGroup(json);
    }

    public synchronized List<String> getScheduleSpecialties(ScheduleInstitute institute)throws IOException,EcampusException{
        String body="{\"branchId\":"+institute.branchId()+",\"instituteId\":"+(institute.id()==null?"null":institute.id())+"}";
        Object parsed=MiniJson.parse(postScheduleJson("/schedule/GetSpecialities",body));List<?> items=parsed instanceof List?asList(parsed):asList(firstJson(asMap(parsed),"Specialities","Specialties","Items","Data"));List<String> result=new ArrayList<>();for(Object item:items){String name=item instanceof Map?jsonText(firstJson(asMap(item),"Name","name")):jsonText(item);if(!name.isEmpty())result.add(name);}return result;
    }

    public synchronized List<ScheduleGroup> getScheduleGroups(ScheduleInstitute institute,String specialty)throws IOException,EcampusException{
        String body="{\"instituteId\":"+(institute.id()==null?"null":institute.id())+",\"branchId\":"+institute.branchId()+",\"specialty\":\""+jsonEscape(specialty)+"\"}";
        Object parsed=MiniJson.parse(postScheduleJson("/schedule/GetAcademicGroups",body));List<?> outer=parsed instanceof List?asList(parsed):asList(firstJson(asMap(parsed),"Groups","Items","Data","Value"));List<ScheduleGroup> result=new ArrayList<>();for(Object value:outer){Map<?,?> item=asMap(value);if(item.get("Value") instanceof List){for(Object nested:asList(item.get("Value")))addGroup(result,asMap(nested));}else addGroup(result,item);}return result;
    }

    public synchronized ScheduleWeek getScheduleWeek(long groupId,String groupName,Calendar monday)throws IOException,EcampusException{
        return getScheduleWeek(new ScheduleTarget(groupId,groupName,ScheduleTarget.GROUP),monday);
    }

    public synchronized ScheduleWeek getScheduleWeek(ScheduleTarget target,Calendar monday)throws IOException,EcampusException{
        java.text.SimpleDateFormat date=new java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US);date.setTimeZone(java.util.TimeZone.getTimeZone("Europe/Moscow"));int week=monday.get(Calendar.WEEK_OF_YEAR);String body="{\"Id\":"+target.id()+",\"date\":\""+date.format(monday.getTime())+"T00:00:00.000Z\",\"targetType\":"+target.type()+"}";String json=postScheduleJson("/schedule/GetSchedule",body);return EcampusScheduleParser.week(target.id(),target.name(),week,json);
    }

    public synchronized ScheduleTarget searchSchedule(String query)throws IOException,EcampusException{
        String value=query==null?"":query.trim();
        if(value.isEmpty())throw new EcampusException(EcampusException.Kind.STATE,"Введите преподавателя, аудиторию или группу");
        String html=getPublicPage("/Schedule/search?q="+urlEncode(value));
        String model=HtmlPayloadParser.normalizeEmbeddedJson(HtmlPayloadParser.assignedJsonObject(html,"Model"));
        return EcampusScheduleParser.target(model);
    }

    public ScheduleWeek parseCachedSchedule(long groupId,String groupName,int week,String json)throws EcampusException{return EcampusScheduleParser.week(groupId,groupName,week,json);}
    public StudiesSnapshot parseCachedStudies(String json)throws EcampusException{return new StudiesSnapshot(json,EcampusDataParser.enrollments(json));}

    public synchronized String getPage(String path) throws IOException, EcampusException {
        return getPage(path, true);
    }

    private String getPage(String path, boolean retryable) throws IOException, EcampusException {
        requireAuthenticated();
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Referer", STUDIES_URI.toString());
        headers.put("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8");
        HttpResponse response = execute(new HttpRequest("GET", internalUri(path), headers, null, retryable));
        rejectExpired(response);
        requireSuccess(response);
        return response.bodyUtf8();
    }

    private String getPublicPage(String path)throws IOException,EcampusException{
        Map<String,String> headers=new LinkedHashMap<>();headers.put("Accept","text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8");HttpResponse response=execute(new HttpRequest("GET",internalUri(path),headers,null,true));requireSuccess(response);return response.bodyUtf8();
    }

    public synchronized String resetDomainPassword() throws IOException, EcampusException {
        return HtmlPayloadParser.domainPassword(getPage("/DomainAccountInfo/GetDomenP", false));
    }

    public synchronized String getDomainUsername() throws IOException, EcampusException {
        return HtmlPayloadParser.domainUsername(getPage("/DomainAccountInfo"));
    }

    public synchronized GradebookSnapshot getGradebook() throws IOException, EcampusException {
        return parseCachedGradebook(getGradebookPayload());
    }

    public synchronized String getGradebookPayload() throws IOException, EcampusException {
        String html = getPage("/details/zachetka");
        return HtmlPayloadParser.normalizeEmbeddedJson(
                HtmlPayloadParser.assignedJsonObject(html, "viewModel"));
    }

    public GradebookSnapshot parseCachedGradebook(String json) throws EcampusException {
        return EcampusDataParser.gradebook(json);
    }

    public synchronized List<ProfileEducation> getProfile() throws IOException, EcampusException {
        List<ProfileEducation> result=HtmlPayloadParser.profileEducations(getPage("/details"));
        List<GradebookSnapshot.Education> gradebook=getGradebook().educations();
        for(int i=0;i<gradebook.size();i++){
            GradebookSnapshot.Education e=gradebook.get(i);
            ProfileEducation d=i<result.size()?result.get(i):null;
            ProfileEducation merged=new ProfileEducation(
                    prefer(d==null?"":d.fullName(),e.fullName()),
                    prefer(d==null?"":d.specialty(),!e.specialtyName().isEmpty()?e.specialtyName():e.specialty()),
                    prefer(d==null?"":d.entranceYear(),e.entranceYear()==null?"":String.valueOf(e.entranceYear())),
                    prefer(d==null?"":d.course(),e.course()==null?"":String.valueOf(e.course())),
                    prefer(d==null?"":d.studyPeriod(),e.studyPeriod()==null?"":String.valueOf(e.studyPeriod())),
                    prefer(d==null?"":d.studyForm(),e.studyForm()),
                    prefer(d==null?"":d.educationLevel(),e.educationLevel()),
                    d==null?"":d.institute(),d==null?"":d.department(),
                    d==null?"":d.adviser(),d==null?"":d.graduateWork());
            if(i<result.size())result.set(i,merged);else result.add(merged);
        }
        return result;
    }

    public synchronized byte[] getUserPicture() throws IOException, EcampusException {
        requireAuthenticated();
        String path = HtmlPayloadParser.userPicturePath(getPage("/details"));
        if (path.isEmpty()) throw new EcampusException(EcampusException.Kind.PARSE,
                "eCampus profile did not contain a user picture");
        Map<String,String> headers = new LinkedHashMap<>();
        headers.put("Referer", BASE_URI.toString() + "/");
        headers.put("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8");
        HttpResponse response = execute(new HttpRequest("GET", internalUri(path), headers, null, true));
        rejectExpired(response);
        requireSuccess(response);
        byte[] image = response.body();
        if (image.length == 0) throw new EcampusException(EcampusException.Kind.PARSE,
                "eCampus returned an empty user picture");
        return image;
    }

    private static String prefer(String primary,String fallback){
        return primary!=null&&primary.matches(".*[\\p{L}\\p{N}].*")?primary:(fallback==null?"":fallback);
    }

    public synchronized CourseResources getCourseResources(String coursePath)
            throws IOException, EcampusException {
        return HtmlPayloadParser.courseResources(getPage(coursePath));
    }

    /** Resources advertised by the studies view-model. The portal renders these only when the matching flag is true. */
    public List<CourseResources.Link> advertisedCourseMaterials(Course course) {
        if (course == null || course.id() == 0) return Collections.emptyList();
        List<CourseResources.Link> links = new ArrayList<>();
        String id = urlEncode(String.valueOf(course.id()));
        if (course.locked()) links.add(new CourseResources.Link("Рабочая программа дисциплины",
                "/program/DownloadForStudent?kodCh=" + id));
        if (course.hasLectures()) links.add(new CourseResources.Link("Курс лекций",
                "/program/FileLectureDownload?kodCh=" + id));
        if (course.hasUmk()) links.add(new CourseResources.Link("Методические указания",
                "/program/FileUMKDownload?kodCh=" + id));
        if (course.hasInstruction()) links.add(new CourseResources.Link("Инструкция",
                "/program/FileInstructionDownload?kodCh=" + id));
        return links;
    }

    /** Downloads a program resource with the same authenticated session used by the studies page. */
    public synchronized DownloadedFile getProgramMaterial(String path)
            throws IOException, EcampusException {
        requireAuthenticated();
        URI uri = internalUri(path);
        if (uri.getPath() == null || !uri.getPath().toLowerCase(Locale.ROOT).startsWith("/program/"))
            throw new EcampusException(EcampusException.Kind.STATE, "Invalid course material route");
        Map<String,String> headers = new LinkedHashMap<>();
        headers.put("Accept", "application/octet-stream,application/pdf,application/zip,*/*;q=0.8");
        headers.put("Referer", STUDIES_URI.toString());
        HttpResponse response = execute(new HttpRequest("GET", uri, headers, null, true));
        rejectExpired(response); requireSuccess(response);
        String contentType = response.firstHeader("Content-Type");
        if (response.body().length == 0 || contentType != null && contentType.toLowerCase(Locale.ROOT).contains("text/html"))
            throw new EcampusException(EcampusException.Kind.PARSE, "eCampus did not return the course material file");
        return new DownloadedFile(response.body(), contentType, response.firstHeader("Content-Disposition"));
    }

    /** Downloads an attachment advertised by a GetLessons item using the active eCampus session. */
    public synchronized DownloadedFile getLessonFile(Lesson lesson)
            throws IOException, EcampusException {
        requireAuthenticated();
        if (lesson == null || !lesson.hasFile()) {
            throw new EcampusException(EcampusException.Kind.STATE, "Lesson has no attachment");
        }
        String path = lesson.fileUrl();
        if (isBlank(path)) {
            if (isBlank(lesson.loadId())) {
                throw new EcampusException(EcampusException.Kind.PARSE,
                        "eCampus marked the lesson attachment but did not return LoadId");
            }
            path = "/studies/GetViewFile?loadId=" + urlEncode(lesson.loadId());
        }
        URI uri = internalUri(path);
        if (uri.getPath() == null || !uri.getPath().toLowerCase(Locale.ROOT).startsWith("/studies/")) {
            throw new EcampusException(EcampusException.Kind.STATE,
                    "Refusing a non-studies attachment path");
        }
        Map<String,String> headers = new LinkedHashMap<>();
        headers.put("Accept", "application/octet-stream,application/pdf,application/zip,*/*;q=0.8");
        headers.put("Referer", BASE_URI.resolve("/studies").toString());
        headers.put("X-Requested-With", "XMLHttpRequest");
        HttpResponse response = execute(new HttpRequest("GET", uri, headers, null, true));
        rejectExpired(response);
        requireSuccess(response);
        if (response.body().length == 0) {
            throw new EcampusException(EcampusException.Kind.PARSE,
                    "eCampus returned an empty lesson attachment");
        }
        String contentType = response.firstHeader("Content-Type");
        if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("text/html")) {
            throw new EcampusException(EcampusException.Kind.PARSE,
                    "eCampus returned a page instead of the lesson attachment");
        }
        return new DownloadedFile(response.body(), contentType,
                response.firstHeader("Content-Disposition"));
    }

    public synchronized PaymentSnapshot getPayments() throws IOException, EcampusException {
        return PaymentSnapshotParser.parse(getPage("/Payment"));
    }

    public synchronized PaymentSnapshot getPaymentDetail(String paymentPath)
            throws IOException, EcampusException {
        requirePaymentPath(paymentPath);
        return PaymentSnapshotParser.parse(getPage(paymentPath));
    }

    public synchronized DownloadedFile getPaymentDocument(String paymentPath)
            throws IOException, EcampusException {
        requireAuthenticated();
        requirePaymentPath(paymentPath);
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Referer", BASE_URI.resolve("/Payment").toString());
        HttpResponse response = execute(new HttpRequest("GET", internalUri(paymentPath), headers, null));
        rejectExpired(response);
        requireSuccess(response);
        return new DownloadedFile(response.body(), response.firstHeader("Content-Type"),
                response.firstHeader("Content-Disposition"));
    }

    public synchronized void signOut() {
        authenticated = false;
        csrfToken = null;
        transport.clearSession();
    }

    public synchronized boolean isAuthenticated() { return authenticated; }

    public synchronized void restoreSession(String cookieHeader) throws EcampusException {
        if (!(transport instanceof JdkHttpTransport)) throw new EcampusException(EcampusException.Kind.STATE, "Session restore unavailable");
        ((JdkHttpTransport) transport).importCookies(cookieHeader);
        authenticated = cookieHeader != null && !cookieHeader.trim().isEmpty();
    }

    public synchronized String exportSession() {
        return transport instanceof JdkHttpTransport ? ((JdkHttpTransport) transport).exportCookies() : "";
    }

    public synchronized List<CampusNotification> getNotifications() throws IOException, EcampusException {
        requireAuthenticated();
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Accept", "application/json, text/javascript, */*; q=0.01");
        headers.put("X-Requested-With", "XMLHttpRequest");
        headers.put("Referer", BASE_URI.resolve("/").toString());
        headers.put("Origin", BASE_URI.toString());
        HttpResponse response = execute(new HttpRequest("POST", internalUri("/NotificationCenter/GetNotificationMessages"),
                headers, null, true));
        rejectExpired(response);
        requireSuccess(response);
        return CampusNotification.parse(response.bodyUtf8().trim());
    }

    public synchronized List<CampusNotification.ChatMessage> getNotificationChat(CampusNotification notification)
            throws IOException, EcampusException {
        requireAuthenticated();
        if (notification.chatKey.isEmpty()) return Collections.emptyList();
        String[] parts = notification.chatKey.split(",");
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("kod_cont", parts[1]);
        fields.put("kod_pr", parts[0]);
        return CampusNotification.ChatMessage.parse(postForm("/journal/getchatasync1", fields, "/"));
    }

    public synchronized String getStudOfficePayload() throws IOException, EcampusException {
        return getAssignedViewModel("/studies/StudOffice");
    }

    public synchronized String getStudentOfficeInfoPayload() throws IOException, EcampusException {
        return postAuthenticatedJson("/studies/GetStudentInfoForStudOffice", "{}");
    }

    public synchronized String getInternalPage(String path) throws IOException, EcampusException {
        requireAuthenticated();
        HttpResponse response=execute(new HttpRequest("GET",internalUri(path),Collections.emptyMap(),null));
        rejectExpired(response); requireSuccess(response); return response.bodyUtf8();
    }

    public synchronized String getTransferOptions(String path, Map<String,String> values) throws IOException,EcampusException {
        requireAuthenticated(); Map<String,String> headers=new LinkedHashMap<>();
        headers.put("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
        headers.put("Accept","application/json, text/javascript, */*; q=0.01");
        headers.put("X-Requested-With","XMLHttpRequest"); headers.put("Referer",BASE_URI.resolve("/admission/RequestForTransfer").toString()); headers.put("Origin",BASE_URI.toString());
        StringBuilder body=new StringBuilder(); for(Map.Entry<String,String> value:values.entrySet()){if(body.length()>0)body.append('&');body.append(URLEncoder.encode(value.getKey(),"UTF-8")).append('=').append(URLEncoder.encode(value.getValue(),"UTF-8"));}
        HttpResponse response=execute(new HttpRequest("POST",internalUri(path),headers,body.toString().getBytes(StandardCharsets.UTF_8),true));
        rejectExpired(response); requireSuccess(response); String json=response.bodyUtf8().trim();
        if(!json.startsWith("["))throw new EcampusException(EcampusException.Kind.PARSE,"eCampus returned unexpected transfer options"); return json;
    }

    private String getAssignedViewModel(String path) throws IOException, EcampusException {
        return HtmlPayloadParser.assignedJsonObject(getInternalPage(path), "viewModel");
    }

    private String postAuthenticatedJson(String path,String json) throws IOException,EcampusException {
        requireAuthenticated(); Map<String,String> headers=new LinkedHashMap<>();
        headers.put("Content-Type","application/json"); headers.put("Accept","application/json, text/javascript, */*; q=0.01");
        headers.put("X-Requested-With","XMLHttpRequest"); headers.put("Referer",BASE_URI.resolve("/").toString()); headers.put("Origin",BASE_URI.toString());
        HttpResponse response=execute(new HttpRequest("POST",internalUri(path),headers,json.getBytes(StandardCharsets.UTF_8),true));
        rejectExpired(response); requireSuccess(response); return response.bodyUtf8().trim();
    }

    private String postStudiesJson(String path, String json) throws IOException, EcampusException {
        requireAuthenticated();
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("X-Requested-With", "XMLHttpRequest");
        headers.put("Referer", STUDIES_URI.toString());
        headers.put("Origin", BASE_URI.toString());
        HttpResponse response = execute(new HttpRequest("POST", internalUri(path), headers,
                json.getBytes(StandardCharsets.UTF_8), true));
        rejectExpired(response);
        requireSuccess(response);
        String body = response.bodyUtf8().trim();
        if (!(body.startsWith("[") || body.startsWith("{"))) {
            throw new EcampusException(EcampusException.Kind.PARSE,
                    "eCampus returned an unexpected JSON response");
        }
        return body;
    }

    private String postScheduleJson(String path,String json)throws IOException,EcampusException{
        Map<String,String> headers=new LinkedHashMap<>();headers.put("Content-Type","application/json");headers.put("Accept","application/json, text/javascript, */*; q=0.01");headers.put("X-Requested-With","XMLHttpRequest");headers.put("Referer",BASE_URI.resolve("/schedule").toString());headers.put("Origin",BASE_URI.toString());HttpResponse response=execute(new HttpRequest("POST",internalUri(path),headers,json.getBytes(StandardCharsets.UTF_8),true));requireSuccess(response);String body=response.bodyUtf8().trim();if(!(body.startsWith("[")||body.startsWith("{")))throw new EcampusException(EcampusException.Kind.PARSE,"eCampus returned an unexpected schedule response");return body;
    }

    private String postForm(String path, Map<String,String> fields, String referer)
            throws IOException, EcampusException {
        Map<String,String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
        headers.put("Accept", "application/json, text/javascript, */*; q=0.01");
        headers.put("X-Requested-With", "XMLHttpRequest");
        headers.put("Referer", BASE_URI.resolve(referer).toString());
        headers.put("Origin", BASE_URI.toString());
        HttpResponse response = execute(new HttpRequest("POST", internalUri(path), headers,
                formEncode(fields).getBytes(StandardCharsets.UTF_8), true));
        rejectExpired(response); requireSuccess(response);
        String body = response.bodyUtf8().trim();
        if (!(body.startsWith("[") || body.startsWith("{")))
            throw new EcampusException(EcampusException.Kind.PARSE, "eCampus returned an unexpected chat response");
        return body;
    }

    private static void addGroup(List<ScheduleGroup> result,Map<?,?> item){long id=jsonNumber(item.get("Id"));String name=jsonText(item.get("Name"));if(id!=0&&!name.isEmpty())result.add(new ScheduleGroup(id,name));}
    private static Object firstJson(Map<?,?> map,String... keys){for(String key:keys)if(map.containsKey(key))return map.get(key);return null;}
    private static Map<?,?> asMap(Object value){return value instanceof Map?(Map<?,?>)value:Collections.emptyMap();}
    private static List<?> asList(Object value){return value instanceof List?(List<?>)value:Collections.emptyList();}
    private static String jsonText(Object value){return value==null?"":String.valueOf(value).trim();}
    private static long jsonNumber(Object value){if(value instanceof Number)return((Number)value).longValue();try{return Long.parseLong(jsonText(value));}catch(Exception e){return 0;}}
    private static String jsonEscape(String value){return value.replace("\\","\\\\").replace("\"","\\\"").replace("\r","\\r").replace("\n","\\n");}

    private HttpResponse execute(HttpRequest request) throws IOException, EcampusException {
        try {
            return transport.execute(request);
        } catch (SocketTimeoutException error) {
            throw new EcampusException(EcampusException.Kind.TIMEOUT,
                    "eCampus request timed out", error);
        } catch (IOException error) {
            throw new EcampusException(EcampusException.Kind.NETWORK,
                    "Could not connect to eCampus", error);
        } catch (RuntimeException error) {
            throw new EcampusException(EcampusException.Kind.HTTP,
                    "eCampus request failed", error);
        }
    }

    private void requireAuthenticated() throws EcampusException {
        if (!authenticated) {
            throw new EcampusException(EcampusException.Kind.STATE, "Sign in to eCampus first");
        }
    }

    private void rejectExpired(HttpResponse response) throws EcampusException {
        String body = response.bodyUtf8();
        if (isLoginPage(response) || response.statusCode() == 401 || response.statusCode() == 403
                || body.contains("Доступ запрещен") || body.contains("Войти в систему")) {
            authenticated = false;
            throw new EcampusException(EcampusException.Kind.SESSION_EXPIRED,
                    "The eCampus session expired");
        }
    }

    private static boolean isLoginPage(HttpResponse response) {
        String path = response.finalUri() == null ? "" : response.finalUri().getPath();
        String body = response.bodyUtf8();
        return path != null && path.toLowerCase(Locale.ROOT).contains("/account/login")
                || body.contains("validation-summary-errors");
    }

    private static void requireSuccess(HttpResponse response) throws EcampusException {
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new EcampusException(EcampusException.Kind.HTTP,
                    "eCampus returned HTTP " + response.statusCode());
        }
    }

    /** Keep authenticated cookies and form bodies on the original eCampus origin. */
    private static URI internalUri(String path) throws EcampusException {
        URI uri;
        try {
            uri = BASE_URI.resolve(path);
        } catch (IllegalArgumentException error) {
            throw new EcampusException(EcampusException.Kind.STATE,
                    "Invalid eCampus path", error);
        }
        if (!"https".equalsIgnoreCase(uri.getScheme())
                || !BASE_URI.getHost().equalsIgnoreCase(uri.getHost())
                || uri.getPort() != -1) {
            throw new EcampusException(EcampusException.Kind.STATE,
                    "Refusing to send the eCampus session outside ecampus.ncfu.ru");
        }
        return uri;
    }

    private static void requirePaymentPath(String path) throws EcampusException {
        URI uri = internalUri(path);
        if (uri.getPath() == null || !uri.getPath().toLowerCase(Locale.ROOT).startsWith("/payment")) {
            throw new EcampusException(EcampusException.Kind.STATE,
                    "Refusing a non-payment authenticated path");
        }
    }

    private static String formEncode(Map<String, String> fields) {
        StringBuilder result = new StringBuilder();
        for (Map.Entry<String, String> field : fields.entrySet()) {
            if (result.length() > 0) result.append('&');
            result.append(urlEncode(field.getKey())).append('=').append(urlEncode(field.getValue()));
        }
        return result.toString();
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (java.io.UnsupportedEncodingException impossible) {
            throw new AssertionError(impossible);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
