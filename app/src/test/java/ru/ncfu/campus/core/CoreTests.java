package ru.ncfu.campus.core;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public final class CoreTests {
    public static void main(String[] args) throws Exception {
        testCsrfExtraction();
        testBalancedViewModelExtraction();
        testLoginContractAndStudies();
        testDomainParsing();
        testRejectedLoginIsTypedAndRedacted();
        testExpiredSessionIsTyped();
        testAuthenticatedRequestsStayOnEcampus();
        testDomainAccountParsing();
        testGradebookNormalization();
        testEmbeddedJsonParseNormalization();
        testProfileNormalization();
        testCompactProfileNormalization();
        testAuthenticatedUserPicture();
        testScheduleNormalization();
        testScheduleTeachingDayNavigation();
        testScheduleCalendarRange();
        testScheduleSemesterWeek();
        testScheduleAdjacentTeachingDay();
        testHorizontalSwipe();
testPublicScheduleWithoutSession();
testScheduleTargetSearch();
testScheduleCacheWindow();
testAcademicSelectionIsolation();
        testAcademicSearch();
        testAcademicAssessmentPresentation();
        testCourseResourceNormalization();
        testAdvertisedCourseMaterialsContract();
        testLessonAttachmentContract();
        testLessonChatMaterialsContract();
        testPaymentNormalizationAndPathSafety();
        testRetryAndNetworkErrorPolicy();
        testAppPolicy();
        testCachedAcademicPayloads();
        testWebSessionCookieBoundary();
        testTransferOptionContract();
        testNotificationChatContract();
        testNotificationMessageMatching();
        testNotificationChatSessionExpiry();
        testInboxDelivery();
        testDocumentExportAfterRecreation();
        testDocumentExportRejectsMissingContent();
        testDocumentExportPropagatesProviderErrors();
        testEcampusDownloadFilenames();
        testExtendedDownloadFilenames();
        testDownloadFilenameSafety();
        testWidgetSchedule();
        testWidgetAcademicIsolation();
        testWidgetProgressAndPrivacy();
        testWidgetScheduleBoundaries();
        testWidgetGradebookPeriods();
        testWidgetLongFieldProjection();
        System.out.println("CoreTests: 51 passed");
    }

    private static void testWidgetSchedule() throws Exception {
        Calendar clock = Calendar.getInstance(TimeZone.getTimeZone("Europe/Moscow"));
        clock.clear();
        clock.set(2026,Calendar.DECEMBER,3,10,0);
        ScheduleWeek week = EcampusScheduleParser.week(7,"Тестовая",49,
                "[{\"Date\":\"2026-12-03\",\"Lessons\":[{\"Discipline\":\"Поздняя\",\"Number\":5},{\"Discipline\":\"Прошедшая\",\"Number\":1},{\"Discipline\":\"Ближайшая\",\"Number\":3,\"Aud\":\"1-10\"}]}]");
        ScheduleWeek next = EcampusScheduleParser.week(7,"Тестовая",50,
                "[{\"Date\":\"2026-12-07\",\"Lessons\":[{\"Discipline\":\"Новая неделя\",\"Number\":2}]}]");
        WidgetContent forecast = WidgetContent.schedule(week,next,clock.getTimeInMillis(),"Тестовая");
        equal("Ближайшая",forecast.main,"nearest future class, not payload order");
        check(forecast.detail.contains("Следующая пара · Тестовая") && forecast.detail.contains("11:20–12:50"), "full time and group");
        equal("ауд. 1-10",forecast.note,"room");
        clock.set(Calendar.HOUR_OF_DAY,21);
        equal("Новая неделя",WidgetContent.schedule(week,next,clock.getTimeInMillis(),"Тестовая").main,"next week fallback");
        clock.add(Calendar.YEAR,1);
        equal("Расписание не загружено",WidgetContent.schedule(week,next,clock.getTimeInMillis(),"Тестовая").main,"past dates are not reused");
        equal("Выберите группу",WidgetContent.schedule(null,null,clock.getTimeInMillis(),"").main,"missing group");
    }

    private static void testWidgetAcademicIsolation() {
        GradebookSnapshot.Entry one = new GradebookSnapshot.Entry("Физика",0,"4","04.01.2026","","");
        GradebookSnapshot.Entry two = new GradebookSnapshot.Entry("Алгебра",0,"5","2026-02-01","","");
        GradebookSnapshot.Entry noDate = new GradebookSnapshot.Entry("Без даты",0,"5","","","");
        GradebookSnapshot.Entry other = new GradebookSnapshot.Entry("История",0,"3","2026-11-30","","");
        GradebookSnapshot.Term termA = new GradebookSnapshot.Term("1",Arrays.asList(one,two,noDate),Collections.emptyList(),Collections.emptyList());
        GradebookSnapshot.Term termB = new GradebookSnapshot.Term("1",Collections.singletonList(other),Collections.emptyList(),Collections.emptyList());
        GradebookSnapshot.Education programA = new GradebookSnapshot.Education(11,"",null,null,"","Физика",null,null,null,
                Collections.singletonList(new GradebookSnapshot.StudyYear("1",Collections.singletonList(termA))));
        GradebookSnapshot.Education programB = new GradebookSnapshot.Education(22,"",null,null,"","История",null,null,null,
                Collections.singletonList(new GradebookSnapshot.StudyYear("1",Collections.singletonList(termB))));
        GradebookSnapshot book = new GradebookSnapshot(Arrays.asList(programA,programB),
                Collections.singletonList(new GradebookSnapshot.Coursework(0,null,null,"Неизвестная программа","5","2026-12-05","","","")));
        equal("Алгебра",WidgetContent.grades(book,11,"").get(1).main,"latest dated result in selected program");
        equal("История",WidgetContent.grades(book,99,"История").get(1).main,"same program name mapping");
        equal("Данных пока нет",WidgetContent.grades(book,99,"Другая программа").get(0).main,"do not mix programs");
        equal(4,WidgetContent.grades(book,11,"").size(),"include grades without date but exclude unscoped coursework");
        equal("Без даты",WidgetContent.grades(book,11,"").get(3).main,"undated grades follow dated grades");
    }

    private static void testWidgetProgressAndPrivacy() {
        WidgetContent progress = WidgetContent.progress(Arrays.asList(
                new Course(1,"Алгебра","",30,50),
                new Course(2,"Физика","",0,100),
                new Course(3,"Зачёт","",0,0)), "1 семестр");
        equal("Предметов: 3",progress.main,"course count");
        equal("Баллы: 30 / 150",progress.detail,"ignore courses without points, count actual zero");
        equal("1 семестр",progress.note,"scope label");
        check(WidgetContent.canShowPersonal(false,true,true),"explicit opt-in");
        check(!WidgetContent.canShowPersonal(false,true,false),"default private");
        check(!WidgetContent.canShowPersonal(true,true,true),"guests can't see cached results");
        check(!WidgetContent.canShowPersonal(false,false,true),"signed out can't see cached results");
    }

    private static void testWidgetScheduleBoundaries() {
        Calendar clock = WidgetContent.moscow(0);
        clock.clear();
        clock.set(2026,Calendar.DECEMBER,3,9,39);
        ScheduleLesson first = new ScheduleLesson("Первая", "Лекция", "08:00", "09:30", 1, 1, "", 0, "", 0, Collections.emptyList(), "", "");
        ScheduleLesson second = new ScheduleLesson("Вторая", "Практика", "09:40", "11:10", 2, 2, "", 0, "", 0, Collections.emptyList(), "", "");
        ScheduleLesson unknown = new ScheduleLesson("Без времени", "", "", "", 0, 0, "", 0, "", 0, Collections.emptyList(), "", "");
        ScheduleWeek week = new ScheduleWeek(7,"Тестовая",49,Arrays.asList(
                new ScheduleDay("2026-12-03","",Arrays.asList(unknown,second,first)),
                new ScheduleDay("2026-12-06","",Collections.singletonList(first)),
                new ScheduleDay("2025-12-03","",Collections.singletonList(first))),"");
        long before = clock.getTimeInMillis();
        equal(before+60000L,WidgetContent.nextScheduleChange(week,null,before),"start boundary");
        check(WidgetContent.schedule(week,null,before,"Тестовая").detail.startsWith("Следующая пара"),"before start");
        clock.set(Calendar.MINUTE,40);
        long start = clock.getTimeInMillis();
        equal("Вторая",WidgetContent.schedule(week,null,start,"Тестовая").main,"same instant becomes ongoing");
        check(WidgetContent.schedule(week,null,start,"Тестовая").detail.startsWith("Сейчас"),"ongoing label");
        equal(start+90L*60000L,WidgetContent.nextScheduleChange(week,null,start),"end boundary");
        clock.set(Calendar.HOUR_OF_DAY,11); clock.set(Calendar.MINUTE,10);
        long end = clock.getTimeInMillis();
        WidgetContent upcoming = WidgetContent.schedule(week,null,end,"Тестовая");
        equal("Первая",upcoming.main,"end boundary exclusive; shows Sunday");
        equal(3,WidgetContent.scheduleOffset(upcoming.scheduleDate,end),"tapping the next class opens its actual day");
        equal(0,WidgetContent.scheduleOffset("2025-12-03",end),"stale date can only open today");
        List<WidgetContent> weekRows = WidgetContent.scheduleWeek(week,end,false,"Тестовая");
        equal(6,weekRows.size(),"keep all valid rows, including without known time and weekends");
        equal("Первая",weekRows.get(1).main,"sorted by time");
        equal("Без времени",weekRows.get(3).main,"untimed last on its date");
        equal("Неделя не загружена",WidgetContent.scheduleWeek(week,end,true,"Тестовая").get(0).main,"do not reuse current data for next");
    }

    private static void testWidgetGradebookPeriods() {
        GradebookSnapshot.StudyYear first = new GradebookSnapshot.StudyYear("1 курс",
                Collections.singletonList(widgetTerm("1 семестр","Прошлый курс")));
        GradebookSnapshot.Term spring = new GradebookSnapshot.Term("4 семестр",
                widgetTerm("4 семестр","Весенний предмет").exams(), Collections.singletonList(
                        new GradebookSnapshot.Entry("Ожидающий зачёт",0,"","","","")), Collections.emptyList());
        GradebookSnapshot.StudyYear second = new GradebookSnapshot.StudyYear("2 курс",
                Arrays.asList(widgetTerm("3 семестр","Осенний предмет"),spring));
        GradebookSnapshot.Education program = new GradebookSnapshot.Education(11,"",2025,2,"","Физика","",null,"",Arrays.asList(first,second));
        GradebookSnapshot.Education another = new GradebookSnapshot.Education(22,"",2026,1,"","Другой","",null,"",Collections.singletonList(first));
        GradebookSnapshot book = new GradebookSnapshot(Arrays.asList(program,another), Arrays.asList(
                new GradebookSnapshot.Coursework(11,2,3,"Своя курсовая","5","","","",""),
                new GradebookSnapshot.Coursework(22,2,3,"Чужая курсовая","5","","","",""),
                new GradebookSnapshot.Coursework(0,2,3,"Неизвестная программа","5","","","",""),
                new GradebookSnapshot.Coursework(11,2,null,"Без семестра","5","","","","")));
        Calendar date = WidgetContent.moscow(0);
        date.set(2026,Calendar.DECEMBER,9,10,0);
        List<WidgetContent> fall = WidgetContent.gradebook(book,11,"",date.getTimeInMillis(),false);
        equal(Arrays.asList("Осенний предмет","Своя курсовая"), widgetNames(fall),"fall term from active course only");
        List<WidgetContent> year = WidgetContent.gradebook(book,11,"",date.getTimeInMillis(),true);
        equal(Arrays.asList("Осенний предмет","Своя курсовая","Весенний предмет","Ожидающий зачёт","Без семестра"),
                widgetNames(year),"year spans both terms and includes year-only scoped coursework");
        date.set(2027,Calendar.JANUARY,9);
        equal(widgetNames(fall),widgetNames(WidgetContent.gradebook(book,11,"",date.getTimeInMillis(),false)),"January still fall term");
        date.set(2027,Calendar.FEBRUARY,9);
        equal(Arrays.asList("Весенний предмет","Ожидающий зачёт"),
                widgetNames(WidgetContent.gradebook(book,11,"",date.getTimeInMillis(),false)),"spring term without fall records");
        check(!widgetNames(WidgetContent.grades(book,11,"")).contains("Ожидающий зачёт"),"only actual marks in grades");
    }

    private static GradebookSnapshot.Term widgetTerm(String name, String subject) {
        return new GradebookSnapshot.Term(name,Collections.singletonList(
                new GradebookSnapshot.Entry(subject,0,"5","2026-02-01","Учитель","Экзамен")),
                Collections.emptyList(),Collections.emptyList());
    }

    private static List<String> widgetNames(List<WidgetContent> rows) {
        List<String> out = new ArrayList<>();
        for (WidgetContent row : rows) if (!row.heading) out.add(row.main);
        return out;
    }

    private static void testWidgetLongFieldProjection() {
        String subject = "Фундаментальные структуры и алгоритмы обработки больших объёмов данных";
        String teacher = "Александрова Екатерина Константиновна";
        String room = "учебный корпус 20, аудитория 1208";
        Calendar date = WidgetContent.moscow(0);
        date.clear(); date.set(2026,Calendar.DECEMBER,3,10,0);
        ScheduleLesson value = new ScheduleLesson(subject,"Лабораторная работа","09:40","11:10",2,2,teacher,0,room,0,Collections.emptyList(),"","");
        ScheduleWeek week = new ScheduleWeek(7,"Группа",49,Collections.singletonList(
                new ScheduleDay("2026-12-03","",Collections.singletonList(value))),"");
        WidgetContent row = WidgetContent.schedule(week,null,date.getTimeInMillis(),"Группа");
        equal(subject,row.main,"full subject");
        check(row.detail.contains("Лабораторная работа") && row.detail.contains("09:40–11:10"),"kind and time");
        check(row.note.contains(teacher) && row.note.contains(room),"full teacher and room");
        List<WidgetContent> progress = WidgetContent.progressRows(Collections.singletonList(new Course(1,subject,"",0,70)),"3 семестр");
        equal(subject,progress.get(1).main,"names remain intact in other widgets");
    }

    private static void testEcampusDownloadFilenames() {
        equal("Лекции_1396273.pdf", AppPolicy.downloadFilename(
                "attachment; filename=\"%D0%9B%D0%B5%D0%BA%D1%86%D0%B8%D0%B8_1396273.pdf\"",
                "Курс лекций.pdf"), "eCampus legacy percent-encoded name");
        equal("Тема + 50%.pdf", AppPolicy.downloadFilename(
                "attachment; filename=\"Тема + 50%.pdf\"", "Материал.pdf"), "literal Unicode name");
        equal("report%20+notes.pdf", AppPolicy.downloadFilename(
                "attachment; filename=report%20+notes.pdf", "Материал.pdf"), "literal ASCII percent name");
    }

    private static void testExtendedDownloadFilenames() {
        String basic = "filename=report.pdf";
        String extended = "FiLeNaMe*=UTF-8'ru'%D0%A2%D0%B5%D0%BC%D0%B0%20+.pdf";
        equal("Тема +.pdf", AppPolicy.downloadFilename("attachment; " + basic + "; " + extended, null),
                "extended name after basic");
        equal("Тема +.pdf", AppPolicy.downloadFilename("attachment; " + extended + "; " + basic, null),
                "extended name before basic");
        equal("report.pdf", AppPolicy.downloadFilename("attachment; " + basic + "; filename*=UTF-8''%D0%ZZ", null),
                "malformed extended name falls back");
        equal("café.pdf", AppPolicy.downloadFilename("attachment; filename*=ISO-8859-1''caf%E9.pdf", null),
                "older extended charset");
        equal("Урок; часть 2.pdf", AppPolicy.downloadFilename(
                "attachment; filename=\"Урок; часть 2.pdf\"", null), "quoted semicolon");
    }

    private static void testDownloadFilenameSafety() {
        equal("Курс лекций.pdf", AppPolicy.downloadFilename("attachment; filename=\"\"", "Курс лекций.pdf"),
                "empty filename uses label");
        equal("_лекции.pdf", AppPolicy.downloadFilename("attachment; filename*=UTF-8''..%2Fлекции.pdf", null),
                "encoded separators sanitized after decoding");
        String longName = AppPolicy.downloadFilename("attachment; filename=\"" + "я".repeat(160) + ".pdf\"", null);
        check(longName.endsWith(".pdf"), "long filename keeps extension");
        check(longName.getBytes(StandardCharsets.UTF_8).length <= 240, "long filename fits Android filesystem");
    }

    private static void testDocumentExportAfterRecreation() throws Exception {
        Path root = Files.createTempDirectory("document-export");
        Path cache = root.resolve("cache");
        Path target = root.resolve("exported.pdf");
        Path staged = null;
        try {
            byte[] expected = new byte[105_321];
            for (int i = 0; i < expected.length; i++) expected[i] = (byte) (i * 13 + 19);
            staged = DocumentFileWriter.stage(cache.toFile(),
                    new DownloadedFile(expected, "application/pdf", null)).toPath();
            Files.createFile(target); // The system picker creates an empty entry first.

            // Recreate the pending source using only the file name saved by the Activity.
            Path restored = cache.resolve(staged.getFileName().toString());
            equal((long) expected.length, DocumentFileWriter.copy(restored.toFile(),
                    () -> Files.newOutputStream(target)), "saved file size");
            check(Arrays.equals(expected, Files.readAllBytes(target)), "saved file bytes");
        } finally {
            if (staged != null) Files.deleteIfExists(staged);
            Files.deleteIfExists(target);
            Files.deleteIfExists(cache);
            Files.delete(root);
        }
    }

    private static void testDocumentExportRejectsMissingContent() throws Exception {
        Path root = Files.createTempDirectory("empty-document");
        Path empty = Files.createFile(root.resolve("empty"));
        try {
            expectExportFailure("Empty download", () -> DocumentFileWriter.stage(root.toFile(),
                    new DownloadedFile(new byte[0], "application/pdf", null)));
            DocumentFileWriter.Destination neverOpen = () -> {
                throw new AssertionError("an invalid source must not open the destination");
            };
            expectExportFailure("No file to save", () -> DocumentFileWriter.copy(empty.toFile(), neverOpen));
            expectExportFailure("No file to save", () -> DocumentFileWriter.copy(null, neverOpen));
        } finally {
            Files.delete(empty);
            Files.delete(root);
        }
    }

    private static void testDocumentExportPropagatesProviderErrors() throws Exception {
        Path source = Files.createTempFile("document-source", ".pdf");
        try {
            Files.write(source, new byte[] {1, 2, 3});
            expectExportFailure("Destination unavailable",
                    () -> DocumentFileWriter.copy(source.toFile(), () -> null));
            expectExportFailure("Write failed", () -> DocumentFileWriter.copy(source.toFile(),
                    () -> new OutputStream() {
                        @Override public void write(int value) throws IOException {
                            throw new IOException("Write failed");
                        }
                    }));
            expectExportFailure("Close failed", () -> DocumentFileWriter.copy(source.toFile(),
                    () -> new OutputStream() {
                        @Override public void write(int value) {}
                        @Override public void close() throws IOException { throw new IOException("Close failed"); }
                    }));
        } finally {
            Files.delete(source);
        }
    }

    @FunctionalInterface
    private interface ExportAction { void run() throws IOException; }

    private static void expectExportFailure(String message, ExportAction action) throws IOException {
        try {
            action.run();
            throw new AssertionError("Expected failed export: " + message);
        } catch (IOException e) {
            equal(message, e.getMessage(), "export failure");
        }
    }

    private static void testAdvertisedCourseMaterialsContract() throws Exception {
        List<Course> parsed=EcampusDataParser.courses("{\"courses\":[{\"Id\":1396273,\"Name\":\"Алгебра\","
                + "\"locked\":false,\"HasLectures\":true,\"HasInstruction\":false,\"HasUMK\":false}]}");
        Course algebra=parsed.get(0);
        check(algebra.hasLectures(),"lecture material flag");
        check(!algebra.hasUmk(),"absent UMK flag");

        FakeTransport transport=preparedLoginTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account","welcome"));
        transport.enqueue(new HttpResponse(200,URI.create("https://ecampus.ncfu.ru/program/FileLectureDownload?kodCh=1396273"),
                Collections.singletonMap("Content-Type",Collections.singletonList("application/pdf")),new byte[]{1,2,3}));
        EcampusApi api=new EcampusApi(transport);api.beginLogin();api.login("me","secret","code");
        List<CourseResources.Link> links=api.advertisedCourseMaterials(algebra);
        equal(1,links.size(),"advertised lecture material count");
        equal("Курс лекций",links.get(0).name(),"advertised lecture label");
        equal("/program/FileLectureDownload?kodCh=1396273",links.get(0).url(),"advertised lecture route");
        equal(3,api.getProgramMaterial(links.get(0).url()).content().length,"lecture material bytes");
        HttpRequest request=transport.requests.get(transport.requests.size()-1);
        equal("/program/FileLectureDownload",request.uri().getPath(),"lecture material endpoint");
        equal("kodCh=1396273",request.uri().getQuery(),"lecture material course id");
    }

    private static void testLessonChatMaterialsContract() throws Exception {
        FakeTransport transport=preparedLoginTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account","welcome"));
        transport.enqueue(ok("https://ecampus.ncfu.ru/journal/getchatasync1",
                "{\"DownloadUrl\":\"/journal/downloadFile\",\"Files\":["
                        + "{\"theme\":\"Алгебра.pdf\",\"FileTypeId\":4,\"Size\":2048}]}"));
        transport.enqueue(new HttpResponse(200,URI.create("https://ecampus.ncfu.ru/journal/downloadFile?kod_pr=30202067&kod_cont=16552295&FileTypeId=4"),
                Collections.singletonMap("Content-Type",Collections.singletonList("application/pdf")),new byte[]{1,2,3,4}));
        EcampusApi api=new EcampusApi(transport);api.beginLogin();api.login("me","secret","code");
        Lesson lesson=new Lesson(7,"Лекция","2026-11-25","101",null,null,null,null,
                null,null,null,null,null,false,false,"16552295",null,30202067);
        List<LessonMaterial> files=api.getLessonMaterials(lesson);
        equal(1,files.size(),"lesson chat material count");
        equal("Алгебра.pdf",files.get(0).name(),"lesson chat material name");
        equal(2048L,files.get(0).size(),"lesson chat material size");
        HttpRequest chat=transport.requests.get(transport.requests.size()-1);
        equal("/journal/getchatasync1",chat.uri().getPath(),"lesson chat endpoint");
        equal("kod_cont=16552295&kod_pr=30202067",new String(chat.body(),StandardCharsets.UTF_8),"lesson chat form body");
        equal(4,api.getLessonMaterial(files.get(0)).content().length,"lesson chat download bytes");
        HttpRequest download=transport.requests.get(transport.requests.size()-1);
        equal("kod_pr=30202067&kod_cont=16552295&FileTypeId=4",download.uri().getQuery(),"lesson material download query");

        List<Lesson> parsed=api.parseCachedLessons("[{\"Id\":1,\"Kod_pr\":30202067,\"LoadId\":16552295}]");
        equal(30202067L,parsed.get(0).kodPr(),"lesson kod_pr parsing");
        equal("16552295",parsed.get(0).loadId(),"lesson kod_cont parsing");
    }

    private static void testLessonAttachmentContract() throws Exception {
        FakeTransport transport=preparedLoginTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account","welcome"));
        transport.enqueue(new HttpResponse(200,URI.create("https://ecampus.ncfu.ru/studies/GetViewFile?loadId=file-42"),
                Collections.singletonMap("Content-Type",Collections.singletonList("application/pdf")),
                new byte[]{1,2,3}));
        EcampusApi api=new EcampusApi(transport);api.beginLogin();api.login("me","secret","code");
        Lesson lesson=new Lesson(7,"Лекция","2026-11-25","101",null,null,null,null,
                null,null,null,null,null,false,true,"file-42",null);
        DownloadedFile file=api.getLessonFile(lesson);
        equal(3,file.content().length,"lesson attachment bytes");
        HttpRequest request=transport.requests.get(transport.requests.size()-1);
        equal("/studies/GetViewFile",request.uri().getPath(),"lesson attachment endpoint");
        equal("loadId=file-42",request.uri().getQuery(),"lesson attachment load id");
        contains(request.headers().get("Referer"),"/studies","lesson attachment referer");

        int count=transport.requests.size();
        Lesson unsafe=new Lesson(8,"Практика",null,null,null,null,null,null,null,null,
                null,null,null,false,true,"x","https://evil.test/file.pdf");
        try { api.getLessonFile(unsafe); fail("external lesson file must be rejected"); }
        catch(EcampusException error){equal(EcampusException.Kind.STATE,error.kind(),"lesson file origin safety");}
        equal(count,transport.requests.size(),"unsafe lesson file must not be requested");
    }

    private static void testTransferOptionContract() throws Exception {
        FakeTransport transport=preparedLoginTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account","welcome"));
        transport.enqueue(ok("https://ecampus.ncfu.ru/Admission/GetLevelsForTransfer","[{\"Id\":2,\"Name\":\"Бакалавриат\"}]"));
        EcampusApi api=new EcampusApi(transport); api.beginLogin(); api.login("me","secret","code");
        String payload=api.getTransferOptions("/Admission/GetLevelsForTransfer",Collections.singletonMap("cityId","7"));
        contains(payload,"Бакалавриат","transfer payload");
        HttpRequest request=transport.requests.get(transport.requests.size()-1);
        equal("/Admission/GetLevelsForTransfer",request.uri().getPath(),"transfer endpoint");
        equal("cityId=7",new String(request.body(),StandardCharsets.UTF_8),"transfer form body");
        contains(request.headers().get("Content-Type"),"application/x-www-form-urlencoded","transfer content type");
    }

    private static void testInboxDelivery() throws Exception {
        List<CampusNotification> items=CampusNotification.parse("{\"Messages\":["
                +"{\"MessageId\":10,\"Title\":\"Справка\",\"DateOfReading\":null},"
                +"{\"MessageId\":11,\"Title\":\"Сообщение\",\"DateOfReading\":null,\"ActionType\":\"OpenChat\"},"
                +"{\"MessageId\":11,\"Title\":\"Дубликат\",\"DateOfReading\":null},"
                +"{\"MessageId\":12,\"DateOfReading\":\"2026-12-01T10:00:00\"},"
                +"{\"MessageId\":13},{\"DateOfReading\":null}]}");
        check(InboxDelivery.newUnread(items,null).isEmpty(),"first poll does not notify about existing history");
        List<CampusNotification> pending=InboxDelivery.newUnread(items,Collections.emptySet());
        equal(2,pending.size(),"all newly unread categories, no duplicate or malformed item");
        equal("10",pending.get(0).id,"certificate status");
        equal("11",pending.get(1).id,"chat message");
        equal(1,InboxDelivery.newUnread(items,Collections.singleton("10")).size(),"seen IDs are not repeated");
        check(InboxDelivery.newUnread(items,new java.util.HashSet<>(java.util.Arrays.asList("10","11"))).isEmpty(),
                "repeated polls do not repost");
    }

    private static void testNotificationChatContract() throws Exception {
        FakeTransport transport=preparedLoginTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account","welcome"));
        String endpoint="https://ecampus.ncfu.ru/NotificationCenter/GetNotificationMessages";
        transport.enqueue(ok(endpoint,"{\"Messages\":[{\"Title\":\"Сообщение\","
                +"\"Message\":\"Автор: Начало объявления\",\"ActionType\":\"OpenChat\","
                +"\"ActionData\":\"101,202\",\"DateOfCreation\":\"2026-12-01T10:00:00.250\"},"
                +"{\"Message\":\"Обычное уведомление\",\"ActionData\":null},"
                +"{\"ActionType\":\"OpenChat\",\"ActionData\":\"https://other.invalid,202\"}]}"));
        transport.enqueue(ok("https://ecampus.ncfu.ru/journal/getchatasync1","{\"Messages\":["
                +"{\"MessageContent\":\"Начало объявления\\nПолный текст\","
                +"\"DateOfSend\":\"2026-12-01T10:00:00.120\"}],\"Files\":[]}"));
        EcampusApi api=new EcampusApi(transport);api.beginLogin();api.login("me","secret","code");
        List<CampusNotification> items=api.getNotifications();
        equal(3,items.size(),"notification count");
        HttpRequest list=transport.requests.get(transport.requests.size()-1);
        equal(endpoint,list.uri().toString(),"notification list endpoint");
        equal("POST",list.method(),"notification list method");
        equal(0,list.body().length,"portal loads list without a body");
        CampusNotification item=items.get(0);
        equal("2026-12-01T10:00:00.250",item.date,"actual notification timestamp key");
        equal("Автор: Начало объявления\nПолный текст",item.fullMessage(item.preview,api.getNotificationChat(item)),
                "author prefix and full message line break retained");
        HttpRequest chat=transport.requests.get(transport.requests.size()-1);
        equal("/journal/getchatasync1",chat.uri().getPath(),"notification chat endpoint");
        equal("POST",chat.method(),"notification chat method");
        equal("https://ecampus.ncfu.ru/",chat.headers().get("Referer"),"notification chat referer");
        equal("kod_cont=202&kod_pr=101",new String(chat.body(),StandardCharsets.UTF_8),"correct notification action mapping");
        int count=transport.requests.size();
        check(api.getNotificationChat(items.get(1)).isEmpty(),"standalone notification has no chat");
        check(api.getNotificationChat(items.get(2)).isEmpty(),"malformed action has no chat");
        equal(count,transport.requests.size(),"no requests for invalid or missing actions");
    }

    private static void testNotificationMessageMatching() throws Exception {
        CampusNotification item=CampusNotification.parse("{\"Messages\":[{"
                +"\"Message\":\"Автор: Начало…\",\"DateOfCreation\":\"2026-12-01T10:00:00.250\"}]}").get(0);
        List<CampusNotification.ChatMessage> messages=CampusNotification.ChatMessage.parse("{\"Messages\":["
                +"{\"MessageContent\":\"Начало прошлого сообщения\",\"DateOfSend\":\"2026-11-30T12:00:00.000\"},"
                +"{\"MessageContent\":\"Начало нужного сообщения\",\"DateOfSend\":\"2026-12-01T10:00:00.120\"},"
                +"{\"MessageContent\":\"Более новый ответ\",\"DateOfSend\":\"2026-12-02T10:00:00.000\"}]}");
        equal("Автор: Начало нужного сообщения",item.fullMessage(item.preview,messages),
                "pick the matching notification rather than the newest reply");
        equal("",item.fullMessage("Незнакомый текст",messages),"unrelated chat content is never substituted");
        equal("",item.fullMessage(item.preview,messages.subList(2,3)),"a sole unrelated reply is never substituted");
        check(CampusNotification.parse("{\"Messages\":[]}").isEmpty(),"empty list");
        check(CampusNotification.ChatMessage.parse("{\"Messages\":[]}").isEmpty(),"empty chat");
    }

    private static void testNotificationChatSessionExpiry() throws Exception {
        FakeTransport transport=preparedLoginTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account","welcome"));
        transport.enqueue(ok("https://ecampus.ncfu.ru/account/login","login page"));
        EcampusApi api=new EcampusApi(transport);api.beginLogin();api.login("me","secret","code");
        CampusNotification item=CampusNotification.parse("[{\"ActionType\":\"OpenChat\",\"ActionData\":\"101,202\"}]").get(0);
        try{
            api.getNotificationChat(item);
            throw new AssertionError("notification chat should preserve session-expiry classification");
        }catch(EcampusException ex){
            equal(EcampusException.Kind.SESSION_EXPIRED,ex.kind(),"notification chat session expiry");
        }
    }

    private static void testAuthenticatedUserPicture() throws Exception {
        String html="<header><img class='avatar' src='/account/userpic?w=300&amp;s=456496' alt='userpic'></header>";
        equal("/account/userpic?w=300&s=456496",HtmlPayloadParser.userPicturePath(html),"user picture path");
        equal("",HtmlPayloadParser.userPicturePath("<img src='https://evil.test/account/userpic?s=1'>"),"external picture rejected");
        FakeTransport transport=preparedLoginTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account","welcome"));
        transport.enqueue(ok("https://ecampus.ncfu.ru/details",html));
        transport.enqueue(new HttpResponse(200,URI.create("https://ecampus.ncfu.ru/account/userpic?w=300&s=456496"),
                Collections.singletonMap("Content-Type",Collections.singletonList("image/jpeg")),new byte[]{1,2,3,4}));
        EcampusApi api=new EcampusApi(transport);api.beginLogin();api.login("me","secret","code");
        equal(4,api.getUserPicture().length,"user picture bytes");
        HttpRequest request=transport.requests.get(transport.requests.size()-1);
        equal("ecampus.ncfu.ru",request.uri().getHost(),"user picture stays on eCampus");
        contains(request.headers().get("Accept"),"image/","user picture accept header");
    }

    private static void testWebSessionCookieBoundary() {
        List<String> cookies=WebSessionCookies.assignments("session=abc; antiforgery=xyz");
        equal(2,cookies.size(),"web session cookie count");
        equal("session=abc; Path=/; Secure",cookies.get(0),"web session cookie flags");
        check(WebSessionCookies.isTrusted(URI.create("https://ecampus.ncfu.ru/details")),"official profile origin");
        check(!WebSessionCookies.isTrusted(URI.create("http://ecampus.ncfu.ru/details")),"reject insecure profile origin");
        check(!WebSessionCookies.isTrusted(URI.create("https://example.org/details")),"reject external profile origin");
    }

    private static void testCachedAcademicPayloads() throws Exception {
        EcampusApi api = new EcampusApi(new FakeTransport());
        equal("Math", api.parseCachedCourses("{\"courses\":[{\"Id\":3,\"Name\":\"Math\"}]}")
                .get(0).name(), "cached courses payload");
        equal("Практика", api.parseCachedLessons("[{\"Id\":4,\"Name\":\"Практика\","
                + "\"Date\":\"2026-10-21T00:00:00\"}]").get(0).name(),
                "cached lessons payload");
        equal(44L, api.parseCachedGradebook("{\"EducationDetails\":[{\"StudentId\":44,"
                + "\"StudyYears\":[]}],\"OVZ\":[]}").educations().get(0).educationId(),
                "cached gradebook payload");
    }

    private static void testAcademicAssessmentPresentation() {
        Course exam = new Course(1,"Право","",0,0,java.util.Arrays.asList(
                new LessonType(1,"Лекция"),new LessonType(2,"Экзамен")));
        Course differentiated = new Course(2,"Практикум","",0,0,java.util.Arrays.asList(
                new LessonType(3,"Дифференцированный зачёт")));
        Course lessonsOnly = new Course(3,"Физика","",0,0,java.util.Arrays.asList(
                new LessonType(4,"Практическое занятие"),new LessonType(5,"Лабораторная работа")));
        equal("Экзамен",AcademicCoursePresentation.assessment(exam),"exam assessment");
        equal("Дифференцированный зачёт",AcademicCoursePresentation.assessment(differentiated),"differentiated assessment");
        equal("",AcademicCoursePresentation.assessment(lessonsOnly),"lesson types are not assessment");
    }

    private static void testCsrfExtraction() throws Exception {
        String html = "<form><input value=\"token&amp;42\" type=\"hidden\" "
                + "name=\"__RequestVerificationToken\"></form>";
        equal("token&42", HtmlPayloadParser.csrfToken(html), "CSRF token");
    }

    private static void testBalancedViewModelExtraction() throws Exception {
        String html = "<script>var viewModel = {\"nested\":{\"value\":1},"
                + "\"text\":\"a } brace\",\"items\":[{\"id\":2}]}; next();</script>";
        equal("{\"nested\":{\"value\":1},\"text\":\"a } brace\",\"items\":[{\"id\":2}]}",
                HtmlPayloadParser.assignedJsonObject(html, "viewModel"), "balanced JSON");
    }

    private static void testLoginContractAndStudies() throws Exception {
        FakeTransport transport = new FakeTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account/login?returnUrl=%2Faccount",
                "<input name='__RequestVerificationToken' value='csrf-123'>"));
        transport.enqueue(new HttpResponse(200, URI.create("https://ecampus.ncfu.ru/Captcha/Captcha"),
                Collections.singletonMap("Content-Type", Collections.singletonList("image/png")),
                new byte[] {1, 2, 3}));
        transport.enqueue(ok("https://ecampus.ncfu.ru/account", "welcome"));
        transport.enqueue(ok("https://ecampus.ncfu.ru/studies",
                "<script>viewModel = {\"specialities\":[{\"Id\":7}]};</script>"));

        EcampusApi api = new EcampusApi(transport);
        CaptchaChallenge challenge = api.beginLogin();
        equal(3, challenge.image().length, "captcha bytes");
        api.login("student@ncfu.ru", "p& ss", "A+1");
        StudiesSnapshot studies = api.getStudies();

        equal("{\"specialities\":[{\"Id\":7}]}", studies.viewModelJson(), "studies JSON");
        equal(1, studies.enrollments().size(), "parsed enrollments");
        equal(1, transport.clearCount, "fresh pending session");
        equal("GET", transport.requests.get(0).method(), "login-page method");
        equal("/Captcha/Captcha", transport.requests.get(1).uri().getPath(), "captcha path");
        HttpRequest login = transport.requests.get(2);
        equal("POST", login.method(), "login method");
        String form = new String(login.body(), StandardCharsets.UTF_8);
        contains(form, "Login=student%40ncfu.ru", "encoded login");
        contains(form, "Password=p%26+ss", "encoded password");
        contains(form, "Code=A%2B1", "encoded captcha");
        contains(form, "__RequestVerificationToken=csrf-123", "CSRF field");
        equal("https://ecampus.ncfu.ru", login.headers().get("Origin"), "origin header");
        equal("1", login.headers().get("Upgrade-Insecure-Requests"), "browser navigation header");
    }

    private static void testDomainParsing() throws Exception {
        String studies = "{\"specialities\":[{\"StudentId\":17,\"SpecialityName\":\"IT\","
                + "\"GroupName\":\"PI-01\",\"AcademicYears\":[{\"Name\":\"2026\","
                + "\"Terms\":[{\"termId\":9,\"Name\":\"Осень\"}]}]}]}";
        List<Enrollment> enrollments = EcampusDataParser.enrollments(studies);
        equal(17L, enrollments.get(0).studentId(), "student id");
        equal("PI-01", enrollments.get(0).groupName(), "group name");
        equal(9L, enrollments.get(0).terms().get(0).id(), "term id");

        List<Course> courses = EcampusDataParser.courses(
                "{\"courses\":[{\"Id\":3,\"Name\":\"Math\",\"CurrentRating\":12.5,\"MaxRating\":20}]}" );
        equal("Math", courses.get(0).name(), "course name");
        equal(12.5, courses.get(0).currentRating(), "course rating");

        List<Lesson> lessons = EcampusDataParser.lessons(
                "[{\"Id\":4294967297,\"Name\":\"Практическое занятие\","
                        + "\"Date\":\"2026-10-19T00:00:00\",\"Room\":\"None\",\"Theme\":\"Матрицы\","
                        + "\"HomeWork\":\"Задачи 1–4\",\"Teacher\":\"Иванов И.И.\","
                        + "\"GradeText\":\"5\",\"GainedScore\":8,\"MaxScore\":10,"
                        + "\"LostScore\":1,\"PenaltyScore\":0,\"Attendance\":2,"
                        + "\"IsCheckpoint\":true,\"HasFile\":true,\"LoadId\":\"file-42\","
                        + "\"FileUrl\":\"/studies/filedownload?id=42\"}]" );
        equal(4294967297L, lessons.get(0).id(), "64-bit lesson id");
        equal(null, lessons.get(0).room(), "None normalization");
        equal("2026-10-19T00:00:00", lessons.get(0).date(), "eCampus ISO lesson date");
        equal("Практическое занятие", lessons.get(0).name(), "lesson type");
        equal("Матрицы", lessons.get(0).theme(), "lesson theme");
        equal("Задачи 1–4", lessons.get(0).homework(), "lesson homework");
        equal("Иванов И.И.", lessons.get(0).teacher(), "lesson teacher");
        equal(Integer.valueOf(2), lessons.get(0).attendance(), "lesson attendance");
        check(lessons.get(0).checkpoint(), "lesson checkpoint");
        check(lessons.get(0).hasFile(), "lesson file marker");
        equal("file-42", lessons.get(0).loadId(), "lesson load id");
        equal("/studies/filedownload?id=42", lessons.get(0).fileUrl(), "lesson file url");
    }

    private static void testRejectedLoginIsTypedAndRedacted() throws Exception {
        FakeTransport transport = preparedLoginTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account/login",
                "<div class='validation-summary-errors'><ul><li>Неверный код</li></ul></div>"));
        EcampusApi api = new EcampusApi(transport);
        api.beginLogin();
        try {
            api.login("me", "super-secret", "bad");
            fail("rejected login should throw");
        } catch (EcampusException error) {
            equal(EcampusException.Kind.AUTHENTICATION, error.kind(), "auth error kind");
            contains(error.getMessage(), "Неверный код", "upstream login error");
            check(!error.getMessage().contains("super-secret"), "password must be redacted");
        }
    }

    private static void testExpiredSessionIsTyped() throws Exception {
        FakeTransport transport = preparedLoginTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account", "welcome"));
        transport.enqueue(new HttpResponse(403, URI.create("https://ecampus.ncfu.ru/studies"),
                Collections.emptyMap(), "forbidden".getBytes(StandardCharsets.UTF_8)));
        EcampusApi api = new EcampusApi(transport);
        api.beginLogin();
        api.login("me", "secret", "code");
        try {
            api.getStudies();
            fail("expired session should throw");
        } catch (EcampusException error) {
            equal(EcampusException.Kind.SESSION_EXPIRED, error.kind(), "session error kind");
            check(!api.isAuthenticated(), "expired session clears auth state");
        }
    }

    private static void testAuthenticatedRequestsStayOnEcampus() throws Exception {
        FakeTransport transport = preparedLoginTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account", "welcome"));
        EcampusApi api = new EcampusApi(transport);
        api.beginLogin();
        api.login("me", "secret", "code");
        int requestCount = transport.requests.size();
        try {
            api.getPage("https://example.test/steal");
            fail("external authenticated page should be rejected");
        } catch (EcampusException error) {
            equal(EcampusException.Kind.STATE, error.kind(), "external URL error kind");
            equal(requestCount, transport.requests.size(), "external URL must not reach transport");
        }
    }

    private static void testDomainAccountParsing() throws Exception {
        String page = "<div class='form-group'><label>Имя пользователя</label>"
                + "<b> student_42 </b></div>";
        equal("student_42", HtmlPayloadParser.domainUsername(page), "domain username");
        equal("P&42", HtmlPayloadParser.domainPassword("{\"Password\":\"P&42\"}"),
                "domain password object");
        equal("plain-pass", HtmlPayloadParser.domainPassword("\"plain-pass\""),
                "domain password string");
    }

    private static void testGradebookNormalization() throws Exception {
        String json = "{\"EducationDetails\":[{\"StudentId\":44,\"FullName\":\" Ivan Petrov \","
                + "\"EntranceYear\":2023,\"Course\":3,\"SpecialtyName\":\" Software \","
                + "\"StudyPeriod\":4.5,\"StudyYears\":[{\"Name\":\"2 курс\",\"Terms\":[{"
                + "\"Name\":\"3 семестр\",\"Exams\":[{\"Discipline\":\" Math \",\"Hours\":72,"
                + "\"Mark\":\" отлично \",\"Date\":\"2026-01-02T00:00:00\",\"Teacher\":\" A \"}],"
                + "\"Zachets\":[],\"Other\":[]}]}]}],\"OVZ\":[{\"EducationId\":44,\"Kurs\":2,"
                + "\"Sem\":3,\"Name\":\"Project\",\"AttName\":\"зачтено\","
                + "\"Date\":\"2026-02-03T10:00:00\"}]}";
        GradebookSnapshot snapshot = EcampusDataParser.gradebook(json);
        equal(1, snapshot.educations().size(), "gradebook education count");
        GradebookSnapshot.Education education = snapshot.educations().get(0);
        equal(44L, education.educationId(), "gradebook education id");
        equal("Ivan Petrov", education.fullName(), "trimmed full name");
        GradebookSnapshot.Entry exam = education.studyYears().get(0).terms().get(0).exams().get(0);
        equal("Math", exam.discipline(), "trimmed discipline");
        equal("2026-01-02", exam.date(), "gradebook date");
        equal("отлично", exam.mark(), "trimmed mark");
        equal("2026-02-03", snapshot.coursework().get(0).date(), "coursework date");
    }

    private static void testEmbeddedJsonParseNormalization() throws Exception {
        String source = "{\"Date\":JSON.parse(\"\\\"2026-04-05T00:00:00\\\"\")}";
        equal("{\"Date\":\"2026-04-05T00:00:00\"}",
                HtmlPayloadParser.normalizeEmbeddedJson(source), "embedded JSON.parse date");
    }

    private static void testProfileNormalization() {
        String html = "<div class='education-details'>"
                + "<div class='row field'><span class='field-label'>Фамилия Имя Отчество</span><span class='value'> Иван Петров </span></div>"
                + "<div class='row field'><span class='field-label'>Направление</span><span class='value'> 09.03.04 </span></div>"
                + "<div class='row field'><span class='field-label'>Институт</span><span class='value'> ИТ </span></div></div>";
        List<ProfileEducation> profile = HtmlPayloadParser.profileEducations(html);
        equal(1, profile.size(), "profile education count");
        equal("Иван Петров", profile.get(0).fullName(), "profile full name");
        equal("09.03.04", profile.get(0).specialty(), "profile specialty");
        equal("ИТ", profile.get(0).institute(), "profile institute");
    }

    private static void testCompactProfileNormalization() {
        String html="<div class='common-pill'><div class='pill-label'><small>09.03.04</small> Программная инженерия</div>"
                +"<span class='bottom-left'>2023</span><span class='bottom-right'>Бакалавриат</span></div>";
        List<ProfileEducation> profile=HtmlPayloadParser.profileEducations(html);
        equal(1,profile.size(),"compact profile count");
        equal("Программная инженерия",profile.get(0).specialty(),"compact specialty");
        equal("2023",profile.get(0).entranceYear(),"compact entrance year");
    }

    private static void testScheduleNormalization() throws Exception {
        String json="[{\"Date\":\"2026-10-19T00:00:00\",\"Lessons\":[{\"Discipline\":\"Math\","
                +"\"LessonType\":\"Лекция\",\"PairNumberStart\":1,\"TeacherId\":55,\"Teacher\":{\"Name\":\"Иванов\"},"
                +"\"RoomId\":77,\"Aud\":{\"Name\":\"1-101\"},\"Groups\":[{\"Id\":88,\"Name\":\"PI-01\",\"Subgroup\":\"(1)\"}]}]}]";
        ScheduleWeek week=EcampusScheduleParser.week(7,"PI-01",43,json);
        equal(1,week.days().size(),"schedule days");equal("Math",week.days().get(0).lessons().get(0).subject(),"schedule subject");
        equal("08:00",week.days().get(0).lessons().get(0).start(),"schedule fallback start");
        equal(1,week.days().get(0).lessons().get(0).pairStart(),"schedule pair number");
        equal(55L,week.days().get(0).lessons().get(0).teacherId(),"schedule teacher id");
        equal(77L,week.days().get(0).lessons().get(0).roomId(),"schedule room id");
        equal(88L,week.days().get(0).lessons().get(0).groups().get(0).id(),"schedule linked group id");
        equal("(1)",week.days().get(0).lessons().get(0).groups().get(0).subgroup(),"schedule group subgroup payload");
        equal("Подгруппа 1",week.days().get(0).lessons().get(0).groups().get(0).subgroupLabel(),"schedule subgroup label");
        equal("",ScheduleLessonGroup.subgroupLabel("(1, 2)"),"all subgroups are not mislabeled as subgroup one");
        equal("",ScheduleLessonGroup.subgroupLabel(""),"empty subgroup stays hidden");
        ScheduleGroup group=EcampusScheduleParser.studentGroup("{\"weekdays\":[{\"Lessons\":[{\"Groups\":[{\"Id\":20038,\"Name\":\"КМБ-с-о-26-1\"}]}]}]}");
        equal(20038L,group.id(),"student schedule group id");equal("КМБ-с-о-26-1",group.name(),"student schedule group name");
    }

    private static void testHorizontalSwipe() {
        HorizontalSwipe swipe = new HorizontalSwipe(16, 56);
        swipe.begin(120, 100, true);
        check(swipe.move(80, 102), "clear horizontal drag captures");
        equal(1, swipe.finish(20, 107), "left advances");
        swipe.begin(120, 100, true);
        check(swipe.move(151, 99), "right captures");
        equal(-1, swipe.finish(200, 105), "right goes back");
        swipe.begin(120, 100, true);
        check(!swipe.move(114, 118) && !swipe.move(12, 118), "vertical scroll never turns into paging");
        equal(0, swipe.finish(11, 120), "vertical gesture does not change day");
        swipe.begin(120, 100, true);
        check(!swipe.move(93, 120), "diagonal drag does not capture");
        equal(0, swipe.finish(25, 30), "diagonal finished without paging");
        swipe.begin(120, 100, true);
        check(!swipe.move(114, 101), "tap does not capture");
        equal(0, swipe.finish(114, 101), "tap does not page");
        swipe.begin(120, 100, false);
        check(!swipe.move(20, 100), "reserved screen edge does not capture");
        equal(0, swipe.finish(1, 100), "edge remains available to Android");
        swipe.begin(120, 100, true);
        check(swipe.move(90, 100), "short movement cancels a tap");
        equal(0, swipe.finish(88, 100), "short drag does not page");
        swipe.begin(120, 100, true);
        check(swipe.move(80, 100), "initial movement captured");
        swipe.cancel();
        equal(0, swipe.finish(20, 100), "cancelled or multi-touch drag does not page");
    }

    private static void testScheduleAdjacentTeachingDay() throws Exception {
        Calendar monday = WidgetContent.moscow(0);
        monday.clear();
        monday.set(2026, Calendar.DECEMBER, 28);
        ScheduleWeek week = EcampusScheduleParser.week(7,"Example",53,"["
                + "{\"Date\":\"2026-12-29\",\"Lessons\":[{\"Discipline\":\"Math\"}]},"
                + "{\"Date\":\"2026-12-30\",\"Lessons\":[]},"
                + "{\"Date\":\"2027-01-03\",\"Lessons\":[{\"Discipline\":\"History\"}]},"
                + "{\"Date\":\"2027-01-04\",\"Lessons\":[{\"Discipline\":\"Outside the week\"}]}]");
        Calendar tuesday = (Calendar) monday.clone();
        tuesday.add(Calendar.DATE, 1);
        Calendar sunday = week.adjacentTeachingDay(monday, tuesday, 1);
        equal("2027-01-03", iso(sunday), "forward skips days without lessons across December");
        equal("2026-12-29", iso(week.adjacentTeachingDay(monday, sunday, -1)), "back skips empty days");
        equal(null, week.adjacentTeachingDay(monday, sunday, 1), "last day delegates to week paging");
        equal(null, week.adjacentTeachingDay(monday, tuesday, -1), "first day delegates to week paging");
        Calendar outside = (Calendar) sunday.clone();
        outside.add(Calendar.DATE, 1);
        equal(null, week.adjacentTeachingDay(monday, outside, 1), "stale date cannot jump backwards");
        equal("2026-12-29", iso(tuesday), "selected date untouched");
    }

    private static void testScheduleSemesterWeek() throws Exception {
        Calendar monday = Calendar.getInstance(TimeZone.getTimeZone("Europe/Moscow"));
        monday.clear();
        monday.set(2026, Calendar.AUGUST, 31);
        equal(1, ScheduleWeek.semesterWeek(monday), "week containing September 1 starts autumn");
        monday.add(Calendar.DATE, 7);
        equal(2, ScheduleWeek.semesterWeek(monday), "second autumn week");
        monday.set(2026, Calendar.DECEMBER, 7);
        ScheduleWeek snapshot = EcampusScheduleParser.week(7, "Example", 50, "[]");
        equal(15, ScheduleWeek.semesterWeek(monday), "December week shown relative to September");
        equal(50, snapshot.week(), "calendar week remains the API/cache identifier");
        equal("2026-12-07", iso(monday), "numbering does not mutate the selected day");
        monday.set(2026, Calendar.DECEMBER, 28);
        equal(18, ScheduleWeek.semesterWeek(monday), "New Year does not reset the autumn count");
        monday.set(2027, Calendar.JANUARY, 25);
        equal(22, ScheduleWeek.semesterWeek(monday), "last January week when February starts on Monday");
        monday.set(2027, Calendar.FEBRUARY, 1);
        equal(1, ScheduleWeek.semesterWeek(monday), "spring starts a new count");
        monday.add(Calendar.DATE, 7);
        equal(2, ScheduleWeek.semesterWeek(monday), "second spring week");
        monday.set(2026, Calendar.JANUARY, 26);
        equal(1, ScheduleWeek.semesterWeek(monday), "the week containing February 1 also starts when it falls on Sunday");
    }

    private static void testScheduleCalendarRange() throws Exception {
        Calendar monday = Calendar.getInstance(TimeZone.getTimeZone("Europe/Moscow"), new Locale("ru"));
        monday.clear();
        monday.set(2026, Calendar.APRIL, 6);
        ScheduleWeek empty = EcampusScheduleParser.week(7, "Example", 15, "[]");
        equal("06.04.26 - 12.04.26", empty.calendarRange(monday), "two-digit fields and full empty week");
        monday.set(2026, Calendar.DECEMBER, 28);
        equal("28.12.26 - 03.01.27", empty.calendarRange(monday), "both calendar years displayed correctly");
        equal("2026-12-28", iso(monday), "range leaves the input date unchanged");
    }

    private static void testScheduleTeachingDayNavigation() throws Exception {
        Calendar monday=Calendar.getInstance(TimeZone.getTimeZone("Europe/Moscow"));
        monday.clear();
        monday.set(2026,Calendar.NOVEMBER,30);
        String payload="["
                + "{\"Date\":\"2026-12-04\",\"Lessons\":[]},"
                + "{\"Date\":\"2026-12-03\",\"Lessons\":[{\"Discipline\":\"Math\"}]},"
                + "{\"Date\":\"2026-11-30\",\"Lessons\":[]},"
                + "{\"Date\":\"2026-12-01\",\"Lessons\":[{\"Discipline\":\"Physics\"}]},"
                + "{\"Date\":\"2026-12-07\",\"Lessons\":[{\"Discipline\":\"Outside the requested week\"}]}]";
        ScheduleWeek week=EcampusScheduleParser.week(7,"Example",49,payload);
        equal("2026-12-01",iso(week.teachingDay(monday,false)),"next opens first day with lessons, not empty Monday");
        equal("2026-12-03",iso(week.teachingDay(monday,true)),"previous opens last day with lessons, not empty Friday");
        equal("2026-11-30",iso(monday),"selection leaves the requested week anchor unchanged");

        ScheduleWeek empty=EcampusScheduleParser.week(7,"Example",49,
                "[{\"Date\":\"2026-12-04\",\"Lessons\":[]}]");
        equal(null,empty.teachingDay(monday,false),"empty destination week has no first teaching day");
        equal(null,empty.teachingDay(monday,true),"empty destination week has no last teaching day");

        monday.set(2026,Calendar.DECEMBER,28);
        ScheduleWeek weekend=EcampusScheduleParser.week(7,"Example",53,
                "[{\"Date\":\"2027-01-03\",\"Lessons\":[{\"Discipline\":\"Math\"}]}]");
        equal("2027-01-03",iso(weekend.teachingDay(monday,true)),"Sunday is selectable across year boundary");
        equal("2027-01-03",iso(weekend.teachingDay(monday,false)),"single Sunday is also the first teaching day");
    }

    private static void testPublicScheduleWithoutSession() throws Exception {
        FakeTransport transport=new FakeTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/schedule/GetSchedule","[]"));
        EcampusApi api=new EcampusApi(transport);
        java.util.Calendar monday=java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Moscow"));
        ScheduleWeek week=api.getScheduleWeek(20038L,"КМБ-с-о-26-1",monday);
        equal(0,week.days().size(),"public schedule days");
        equal("/schedule/GetSchedule",transport.requests.get(0).uri().getPath(),"public schedule path");
    }

    private static void testScheduleTargetSearch() throws Exception {
        FakeTransport transport=new FakeTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/Schedule/teacher/529894","<script>var Model = {\"weekdays\":[],\"Model\":{\"Id\":529894,\"Name\":\"Иванов И.И.\",\"Type\":1}};</script>"));
        EcampusApi api=new EcampusApi(transport);
        ScheduleTarget target=api.searchSchedule("Иванов И.И.");
        equal(529894L,target.id(),"search target id");equal(ScheduleTarget.TEACHER,target.type(),"search target type");
        equal("Иванов ИИ",target.compactLabel(),"teacher compact label");
        equal("Аудитория 9-413",new ScheduleTarget(1,"9-413",ScheduleTarget.ROOM).compactLabel(),"room compact label");
        equal("/Schedule/search",transport.requests.get(0).uri().getPath(),"search target path");
        contains(transport.requests.get(0).uri().getRawQuery(),"q=", "search target query");
    }

    private static void testScheduleCacheWindow() {
        Calendar sunday=Calendar.getInstance(TimeZone.getTimeZone("Europe/Moscow"));
        sunday.clear();sunday.set(2027,Calendar.JANUARY,3,18,45,12);
        List<Calendar> weeks=ScheduleCacheWindow.mondays(sunday);
        equal(2,weeks.size(),"cache window weeks");
        equal("2026-12-28",iso(weeks.get(0)),"cache current week across year boundary");
        equal("2027-01-04",iso(weeks.get(1)),"cache next week across year boundary");
        equal(0,weeks.get(0).get(Calendar.HOUR_OF_DAY),"cache week normalized hour");
    }

    private static void testAcademicSelectionIsolation() throws Exception {
        Enrollment first=new Enrollment(11,"Program A","A",Collections.singletonList(new AcademicTerm(101,"1 семестр","1 курс")));
        Enrollment second=new Enrollment(22,"Program B","B",Collections.singletonList(new AcademicTerm(202,"3 семестр","2 курс")));
        equal(22L,AcademicSelection.enrollment(java.util.Arrays.asList(first,second),22).studentId(),"selected education");
        equal(202L,AcademicSelection.term(second,202).id(),"selected term");
        String json="{\"EducationDetails\":[{\"StudentId\":11,\"StudyYears\":[]},{\"StudentId\":22,\"StudyYears\":[]}],\"OVZ\":[]}";
        GradebookSnapshot snapshot=EcampusDataParser.gradebook(json);
        equal(22L,AcademicSelection.education(snapshot,22).educationId(),"gradebook education isolation");
        equal(null,AcademicSelection.education(snapshot,99),"unknown education is not mixed");
        check(AcademicSelection.sameTerm("3 семестр","Семестр 3"),"term labels match by number");
        List<AcademicTerm> datedTerms=java.util.Arrays.asList(
                new AcademicTerm(301,"1 семестр","2025–2026"),
                new AcademicTerm(302,"2 семестр","2025–2026"),
                new AcademicTerm(303,"3 семестр","2026–2027"),
                new AcademicTerm(304,"4 семестр","2026–2027"));
        Enrollment dated=new Enrollment(33,"Program C","C",datedTerms);
        equal(303L,AcademicSelection.currentTerm(dated,2026,10).id(),"current autumn semester");
        equal(304L,AcademicSelection.currentTerm(dated,2027,3).id(),"current spring semester");
        equal(303L,AcademicSelection.termForCourse(dated,2,10).id(),"server course autumn semester");
        equal(304L,AcademicSelection.termForCourse(dated,2,3).id(),"server course spring semester");
        check(AcademicSelection.sameProgramName("Компьютерная безопасность","Компьютерная безопасность (специалитет)"),"profile program matching");
        equal(Integer.valueOf(1),AcademicSelection.courseNumber("Курс 1"),"profile course number");
    }

    private static void testAcademicSearch(){
        check(AcademicSelection.matchesQuery("Математический анализ","м"),"one-letter Cyrillic query");
        check(AcademicSelection.matchesQuery("Английский язык","ЯЗЫК"),"case-insensitive query");
        check(!AcademicSelection.matchesQuery("Физика","м"),"unmatched subject excluded");
        check(AcademicSelection.matchesQuery("Любой предмет"," "),"empty query includes all subjects");
    }

    private static String iso(Calendar value) {
        SimpleDateFormat format=new SimpleDateFormat("yyyy-MM-dd",Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Europe/Moscow"));
        return format.format(value.getTime());
    }

    private static void testCourseResourceNormalization() {
        String html = "<table class='grades-table'><tr><th>Date</th></tr><tr><td> 01.02 </td><td><b>5</b></td></tr></table>"
                + "<a href='/files/report.pdf?download=1'> Report </a>"
                + "<a href='https://video.example/lesson'> Video </a>"
                + "<a href='https://ecampus.ncfu.ru/studies'>Internal</a>";
        CourseResources resources = HtmlPayloadParser.courseResources(html);
        equal(1, resources.gradeRows().size(), "course grade row count");
        equal("5", resources.gradeRows().get(0).get(1), "course grade cell text");
        equal("https://ecampus.ncfu.ru/files/report.pdf?download=1",
                resources.files().get(0).url(), "absolute file URL");
        equal("Video", resources.externalLinks().get(0).name(), "external resource name");
        equal(1, resources.externalLinks().size(), "internal links excluded");
    }

    private static void testPaymentNormalizationAndPathSafety() throws Exception {
        String html = "<div class='row field'><span class='field-label'>Название задолженности:</span><span class='value'> Общежитие </span></div>"
                + "<div class='row field'><span class='field-label'>Сумма в рублях:</span><span class='value'> 1200.50 </span></div>"
                + "<div><a href='/Payment/Download?id=7'>Скачать квитанцию</a></div><hr>"
                + "<div class='alert-warning'> Оплатите до пятницы </div>";
        PaymentSnapshot snapshot = HtmlPayloadParser.payments(html);
        equal(1, snapshot.items().size(), "payment item count");
        equal("Общежитие", snapshot.items().get(0).title(), "payment title");
        equal("1200.50", snapshot.items().get(0).amount(), "payment amount");
        equal("/Payment/Download?id=7", snapshot.items().get(0).documents().get(0).path(), "payment document path");
        equal("Оплатите до пятницы", snapshot.notice(), "payment notice");

        FakeTransport transport = preparedLoginTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account", "welcome"));
        EcampusApi api = new EcampusApi(transport); api.beginLogin(); api.login("me", "secret", "code");
        int count = transport.requests.size();
        try { api.getPaymentDetail("/details"); fail("non-payment path should be rejected"); }
        catch (EcampusException error) { equal(EcampusException.Kind.STATE, error.kind(), "payment path error"); }
        equal(count, transport.requests.size(), "unsafe payment path must not be requested");
    }

    private static void testRetryAndNetworkErrorPolicy() throws Exception {
        HttpRequest get = new HttpRequest("GET", URI.create("https://ecampus.ncfu.ru/studies"), Collections.emptyMap(), null);
        HttpRequest post = new HttpRequest("POST", URI.create("https://ecampus.ncfu.ru/account/login"), Collections.emptyMap(), new byte[] {1});
        check(get.retryable(), "GET should be retryable");
        check(!post.retryable(), "login POST must not be replayed");

        FakeTransport transport = new FakeTransport();
        transport.failure = new IOException("secret network detail");
        EcampusApi api = new EcampusApi(transport);
        try { api.beginLogin(); fail("network failure should be typed"); }
        catch (EcampusException error) {
            equal(EcampusException.Kind.NETWORK, error.kind(), "network error kind");
            check(!error.getMessage().contains("secret"), "transport detail should not reach user message");
        }
        FakeTransport timeoutTransport = new FakeTransport();
        timeoutTransport.failure = new SocketTimeoutException("read timed out");
        try { new EcampusApi(timeoutTransport).beginLogin(); fail("timeout should be typed"); }
        catch (EcampusException error) { equal(EcampusException.Kind.TIMEOUT, error.kind(), "timeout error kind"); }
    }

    private static void testAppPolicy() {
        check(AppPolicy.isInternalUrl("https://ecampus.ncfu.ru/studies"),
                "original eCampus URL must stay in the app");
        check(!AppPolicy.isInternalUrl("http://ecampus.ncfu.ru/studies"),
                "cleartext URL must be rejected");
        check(!AppPolicy.isInternalUrl("https://ecampus.ncfu.ru.evil.test/"),
                "lookalike host must be rejected");
        equal("_report_2026_.pdf", AppPolicy.safeFilename("../report:2026?.pdf"),
                "safe download filename");
    }

    private static FakeTransport preparedLoginTransport() {
        FakeTransport transport = new FakeTransport();
        transport.enqueue(ok("https://ecampus.ncfu.ru/account/login",
                "<input name=\"__RequestVerificationToken\" value=\"csrf\">"));
        transport.enqueue(new HttpResponse(200, URI.create("https://ecampus.ncfu.ru/Captcha/Captcha"),
                Collections.emptyMap(), new byte[] {1}));
        return transport;
    }

    private static HttpResponse ok(String uri, String body) {
        return new HttpResponse(200, URI.create(uri), Collections.emptyMap(),
                body.getBytes(StandardCharsets.UTF_8));
    }

    private static void equal(Object expected, Object actual, String label) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }

    private static void contains(String actual, String expected, String label) {
        check(actual.contains(expected), label + ": missing " + expected + " in " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void fail(String message) { throw new AssertionError(message); }

    private static final class FakeTransport implements HttpTransport {
        final Deque<HttpResponse> responses = new ArrayDeque<>();
        final List<HttpRequest> requests = new ArrayList<>();
        int clearCount;
        IOException failure;

        void enqueue(HttpResponse response) { responses.add(response); }

        @Override public HttpResponse execute(HttpRequest request) throws IOException {
            requests.add(request);
            if (failure != null) throw failure;
            if (responses.isEmpty()) throw new IOException("No fake response");
            return responses.remove();
        }

        @Override public void clearSession() { clearCount++; }
    }
}
