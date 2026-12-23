package org.fenixedu.bennu.core.domainbrowser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.StreamSupport;

import javax.ws.rs.client.Entity;
import javax.ws.rs.client.Invocation.Builder;
import javax.ws.rs.client.WebTarget;
import javax.ws.rs.container.ContainerRequestContext;
import javax.ws.rs.container.ContainerRequestFilter;
import javax.ws.rs.container.ContainerResponseContext;
import javax.ws.rs.container.ContainerResponseFilter;
import javax.ws.rs.container.PreMatching;
import javax.ws.rs.core.Application;
import javax.ws.rs.core.Response;

import org.fenixedu.bennu.core.api.AuditLogResource;
import org.fenixedu.bennu.core.api.DomainBrowserResource;
import org.fenixedu.bennu.core.domain.Bennu;
import org.fenixedu.bennu.core.domain.User;
import org.fenixedu.bennu.core.domain.UserProfile;
import org.fenixedu.bennu.core.example.domain.browser.Book;
import org.fenixedu.bennu.core.example.domain.browser.Comic;
import org.fenixedu.bennu.core.example.domain.browser.Shelf;
import org.fenixedu.bennu.core.groups.Group;
import org.fenixedu.bennu.core.rest.JsonBodyReaderWriter;
import org.fenixedu.bennu.core.rest.ThrowableExceptionMapper;
import org.fenixedu.bennu.core.security.Authenticate;
import org.fenixedu.bennu.core.security.CSRFFeature;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.test.JerseyTest;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import pt.ist.fenixframework.FenixFramework;

/**
 * Tests the domain browser through its REST API. As in production, each request runs in a read-only transaction.
 */
@RunWith(JUnit4.class)
public class DomainBrowserTest extends JerseyTest {

    private static final String BASE = "/bennu-core/domain-browser";

    private static User manager;
    private static User otherManager;
    private static User regularUser;

    private static volatile User currentUser;

    private String shelf;
    private String book;

    /** Does what CloseTransactionFilter and SetUserViewFilter do */
    @PreMatching
    public static class RequestContext implements ContainerRequestFilter, ContainerResponseFilter {
        @Override
        public void filter(ContainerRequestContext request) throws IOException {
            try {
                FenixFramework.getTransactionManager().begin(true);
            } catch (Exception e) {
                throw new IOException(e);
            }
            Authenticate.mock(currentUser, "test");
        }

        @Override
        public void filter(ContainerRequestContext request, ContainerResponseContext response) throws IOException {
            Authenticate.unmock();
            try {
                assertNotNull("The request lost its transaction", FenixFramework.getTransaction());
                FenixFramework.getTransactionManager().commit();
            } catch (Exception e) {
                throw new IOException(e);
            }
        }
    }

    @Override
    protected Application configure() {
        return new ResourceConfig(DomainBrowserResource.class, AuditLogResource.class, RequestContext.class, CSRFFeature.class,
                JsonBodyReaderWriter.class, ThrowableExceptionMapper.class);
    }

    private static <T> T atomic(Callable<T> callable) {
        try {
            return FenixFramework.getTransactionManager().withTransaction(callable);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @BeforeClass
    public static void createUsers() {
        atomic(() -> {
            FenixFramework.getDomainRoot().setBennu(Bennu.getInstance());
            manager = user("manager");
            otherManager = user("other");
            regularUser = user("regular");
            Group.managers().mutator().grant(manager).mutator().grant(otherManager);
            return null;
        });
    }

    private static User user(String name) {
        return new User(name, new UserProfile(name, "Test", null, name + "@example.org", Locale.getDefault()));
    }

    @Before
    public void createObjects() {
        currentUser = manager;
        atomic(() -> {
            Shelf newShelf = new Shelf("Novels");
            shelf = newShelf.getExternalId();
            book = Book.create("Os Maias", newShelf).getExternalId();
            return null;
        });
    }

    @After
    public void closeSessions() {
        EditSessions.shutdown();
        assertNull(FenixFramework.getTransaction());
    }

    // Requests

    private Builder request(String path, String session) {
        WebTarget target = target(BASE + path);
        return (session == null ? target : target.queryParam("session", session)).request().header("X-Requested-With", "test");
    }

    private static JsonElement json(int status, Response response) {
        String body = response.readEntity(String.class);
        assertEquals(body, status, response.getStatus());
        return new JsonParser().parse(body);
    }

    private JsonObject get(String path, String session) {
        return json(200, request(path, session).get()).getAsJsonObject();
    }

    private JsonObject post(int status, String path, String body) {
        return json(status, request(path, null).post(Entity.json(body))).getAsJsonObject();
    }

    private String open() {
        return post(200, "/session", "{}").get("id").getAsString();
    }

    private JsonObject perform(int status, String session, String body) {
        return post(status, "/session/" + session + "/operations",
                body.replace('\'', '"').replace("$book", book).replace("$shelf", shelf));
    }

    private JsonObject commit(int status, String session) {
        return post(status, "/session/" + session + "/commit", "{}");
    }

    private JsonObject abort(String session) {
        return json(200, request("/session/" + session, null).delete()).getAsJsonObject();
    }

    private static JsonObject named(JsonElement list, String name) {
        return StreamSupport.stream(list.getAsJsonArray().spliterator(), false).map(JsonElement::getAsJsonObject)
                .filter(item -> item.get("name").getAsString().equals(name)).findAny().orElseThrow(AssertionError::new);
    }

    private JsonElement slot(String oid, String name, String session) {
        return named(get("/objects/" + oid, session).get("slots"), name).get("value");
    }

    private JsonObject set(int status, String session, String slot, String value) {
        return perform(status, session, "{'operation':'SET_SLOT','object':'$book','field':'" + slot + "','value':" + value + "}");
    }

    private int relationSize(String session) {
        return get("/objects/" + shelf + "/relations/book/count", session).get("size").getAsInt();
    }

    private JsonArray auditOf(String session) {
        return json(200, target("/bennu-core/audit-log").queryParam("context", session).queryParam("limit", 200).request().get())
                .getAsJsonObject().getAsJsonArray("items");
    }

    private JsonObject lastAuditOf(String session) {
        return auditOf(session).get(0).getAsJsonObject();
    }

    private JsonObject verifyLog() {
        return json(200, target("/bennu-core/audit-log/verification").request().get()).getAsJsonObject();
    }

    // Navigation

    @Test
    public void onlyManagersHaveAccess() {
        currentUser = regularUser;
        assertEquals(404, request("", null).get().getStatus());
        assertEquals(404, request("/objects/" + book, null).get().getStatus());
        assertEquals(404, request("/session", null).post(Entity.json("{}")).getStatus());
        assertEquals(404, target("/bennu-core/audit-log").request().get().getStatus());
        assertEquals(404, target("/bennu-core/audit-log/verification").request().get().getStatus());
    }

    @Test
    public void changesRequireTheCsrfHeader() {
        assertEquals(400, target(BASE + "/session").request().post(Entity.json("{}")).getStatus());
    }

    @Test
    public void describesTheUserAndTheLanguages() {
        JsonObject start = get("", null);
        assertEquals("manager", start.get("username").getAsString());
        assertEquals("manager Test", start.get("name").getAsString());
        assertTrue(start.get("avatarUrl").getAsString().contains("manager"));
        JsonObject language = start.getAsJsonArray("supportedLocales").get(0).getAsJsonObject();
        assertEquals("pt-PT", language.get("tag").getAsString());
        assertEquals("Português", language.get("name").getAsString());
    }

    @Test
    public void navigatesFromTheRoot() {
        String root = get("", null).get("root").getAsString();
        JsonObject bennu = named(get("/objects/" + root, null).get("relationSlots"), "bennu").getAsJsonObject("value");
        JsonObject users = get("/objects/" + bennu.get("oid").getAsString() + "/relations/user", null);
        assertTrue(users.get("totalItems").getAsInt() >= 3);
        assertTrue(users.toString().contains("\"label\":\"manager\""));
    }

    @Test
    public void relationsArePagedAndFiltered() {
        atomic(() -> {
            Shelf target = FenixFramework.getDomainObject(shelf);
            for (int i = 0; i < 30; i++) {
                Book.create("Book " + i, target);
            }
            new Comic("Comic", "Someone").setShelf(target);
            return null;
        });
        String path = BASE + "/objects/" + shelf + "/relations/book";
        assertEquals(32, relationSize(null));
        JsonObject page = json(200, target(path).queryParam("skip", 30).queryParam("limit", 10).request().get())
                .getAsJsonObject();
        assertEquals(32, page.get("totalItems").getAsInt());
        assertEquals(2, page.getAsJsonArray("items").size());
        JsonObject comics = json(200, target(path).queryParam("query", "comic").request().get()).getAsJsonObject();
        assertEquals(1, comics.get("totalItems").getAsInt());
    }

    @Test
    public void unknownThingsAreNotFound() {
        assertEquals(404, request("/objects/ffffffffff", null).get().getStatus());
        assertEquals(404, request("/objects/rubbish", null).get().getStatus());
        assertEquals(400, request("/objects/" + book + "/relations/nothing", null).get().getStatus());
        assertEquals(404, request("/classes/java.lang.String", null).get().getStatus());
    }

    @Test
    public void describesClasses() {
        JsonArray found = json(200, target(BASE + "/classes").queryParam("query", "browser comic").request().get())
                .getAsJsonArray();
        assertEquals(1, found.size());
        JsonObject comic = get("/classes/" + Comic.class.getName(), null);
        assertNotNull(named(comic.get("slots"), "title"));
        assertEquals("Comic(java.lang.String, java.lang.String)", comic.getAsJsonArray("constructors").get(0).getAsJsonObject()
                .get("signature").getAsString());
        assertNotNull(named(comic.get("staticMethods"), "create"));
    }

    @Test
    public void listsMethodsOfEveryVisibility() {
        JsonArray methods = json(200, request("/objects/" + book + "/methods", null).get()).getAsJsonArray();
        assertEquals("private", named(methods, "join").get("visibility").getAsString());
        assertFalse(named(methods, "addPages").get("generated").getAsBoolean());
        assertTrue(named(methods, "setPages").get("generated").getAsBoolean());
        assertTrue(named(methods, "unsupported").getAsJsonArray("parameters").get(0).getAsJsonObject().get("kind").isJsonNull());
        assertFalse(methods.toString().contains("$"));
        assertFalse(methods.toString().contains("\"name\":\"deleteDomainObject\""));
    }

    // Edit session

    @Test
    public void changesAreOnlyVisibleToOthersAfterTheCommit() {
        String session = open();
        set(200, session, "title", "'A Relíquia'");
        assertEquals("A Relíquia", slot(book, "title", session).getAsString());
        assertEquals("Os Maias", slot(book, "title", null).getAsString());
        assertFalse(commit(200, session).get("open").getAsBoolean());
        assertEquals("A Relíquia", slot(book, "title", null).getAsString());
        assertEquals(410, request("/objects/" + book, session).get().getStatus());
    }

    @Test
    public void abortDiscardsEverything() {
        String session = open();
        set(200, session, "title", "'X'");
        abort(session);
        assertEquals("Os Maias", slot(book, "title", null).getAsString());
        assertEquals(0, auditOf(session).size());
        commit(410, session);
    }

    @Test
    public void openingTwiceContinuesTheSameSession() {
        String session = open();
        assertEquals(session, open());
        assertEquals(session, get("", null).getAsJsonObject("session").get("id").getAsString());
        currentUser = otherManager;
        set(410, session, "title", "'X'");
        assertFalse(session.equals(open()));
    }

    @Test
    public void everyTypeCanBeChanged() {
        String session = open();
        String[][] values = { { "pages", "12" }, { "copies", "'9007199254740993'" }, { "available", "true" },
                { "price", "'12.50'" }, { "publishedOn", "'1888-06-01'" }, { "language", "'pt-PT'" },
                { "summary", "{'pt-PT':'Olá','en-GB':'Hello'}" }, { "data", "{'a':null,'b':[1,2]}" } };
        for (String[] value : values) {
            set(200, session, value[0], value[1]);
        }
        set(200, session, "boughtAt", "'2026-01-02T03:04:05'");
        set(200, session, "cover", "'" + Base64.getEncoder().encodeToString("img".getBytes(StandardCharsets.UTF_8)) + "'");
        commit(200, session);

        for (String[] value : values) {
            assertEquals(value[0], new JsonParser().parse(value[1].replace('\'', '"')), slot(book, value[0], null));
        }
        assertTrue(slot(book, "boughtAt", null).getAsString().startsWith("2026-01-02T03:04:05"));
        assertEquals("img", request("/objects/" + book + "/slots/cover/content", null).get(String.class));

        session = open();
        set(200, session, "pages", "null");
        commit(200, session);
        assertTrue(slot(book, "pages", null).isJsonNull());
        assertEquals("12", lastAuditOf(session).get("oldValue").getAsString());
        assertFalse(lastAuditOf(session).has("newValue"));
    }

    @Test
    public void invalidValuesAreRefusedAndLeaveNoTrace() {
        String session = open();
        set(400, session, "pages", "'many'");
        set(400, session, "pages", "1.5");
        set(400, session, "copies", "null");
        set(400, session, "publishedOn", "'yesterday'");
        set(400, session, "nothing", "1");
        perform(400, session, "{'operation':'SET_RELATION','object':'$book','field':'shelf','value':'$book'}");
        perform(400, session, "{'operation':'DANCE'}");
        assertEquals(0, get("", null).getAsJsonObject("session").getAsJsonArray("operations").size());
        commit(200, session);
    }

    @Test
    public void relationsCanBeChanged() {
        String session = open();
        perform(200, session, "{'operation':'SET_RELATION','object':'$book','field':'shelf','value':null}");
        assertEquals(0, relationSize(session));
        perform(200, session, "{'operation':'ADD','object':'$shelf','field':'book','value':'$book'}");
        assertEquals(1, relationSize(session));
        perform(200, session, "{'operation':'REMOVE','object':'$shelf','field':'book','value':'$book'}");
        commit(200, session);
        assertEquals(0, relationSize(null));
        assertEquals(3, auditOf(session).size());
        assertEquals("REMOVE", lastAuditOf(session).get("operation").getAsString());
        assertEquals(book, lastAuditOf(session).get("oldValue").getAsString());
    }

    // Methods

    @Test
    public void methodsCanBeInvoked() {
        String session = open();
        String invoke = "{'operation':'INVOKE','object':'$book',";
        assertEquals(5, perform(200, session, invoke + "'method':'addPages(int)','arguments':[5]}").get("result").getAsInt());
        assertEquals("a-b:DAYS",
                perform(200, session, invoke + "'method':'join(java.util.List, java.util.concurrent.TimeUnit)',"
                        + "'arguments':[['a','b'],'DAYS']}").get("result").getAsString());
        perform(400, session, invoke + "'method':'addPages(int)','arguments':[]}");
        perform(400, session, invoke + "'method':'nothing()'}");
        commit(200, session);
        assertEquals(5, slot(book, "pages", null).getAsInt());

        // what the method did to the object is also in the log
        JsonArray log = auditOf(session);
        assertEquals(3, log.size());
        JsonObject change = log.get(1).getAsJsonObject();
        assertEquals("CHANGE", change.get("operation").getAsString());
        assertEquals("pages", change.get("field").getAsString());
        assertEquals("5", change.get("newValue").getAsString());
        JsonObject invocation = log.get(2).getAsJsonObject();
        assertEquals("INVOKE", invocation.get("operation").getAsString());
        assertEquals("addPages(int)", invocation.get("field").getAsString());
        assertEquals("[5] → 5", invocation.get("newValue").getAsString());
    }

    @Test
    public void failedInvocationsMustBeConfirmedToCommit() {
        String session = open();
        JsonObject error = perform(422, session, "{'operation':'INVOKE','object':'$book','method':'failHalfway()'}");
        assertEquals("IllegalStateException: ran out of paper", error.get("message").getAsString());
        assertEquals("unconfirmedFailures", commit(409, session).get("error").getAsString());
        // the session is still there, with what the method did before failing
        assertEquals(-1, slot(book, "pages", session).getAsInt());
        json(200, target(BASE + "/session/" + session + "/commit").queryParam("acceptFailures", true).request()
                .header("X-Requested-With", "test").post(Entity.json("{}")));
        assertEquals(-1, slot(book, "pages", null).getAsInt());
        assertTrue(auditOf(session).toString().contains("INVOKE_FAILED"));
    }

    @Test
    public void errorsThrownByMethodsDoNotEndTheSession() {
        String session = open();
        perform(422, session, "{'operation':'INVOKE','object':'$book','method':'failWithError()'}");
        set(200, session, "title", "'X'");
        abort(session);
    }

    // Creation and deletion

    @Test
    public void objectsCanBeCreatedByConstructorsAndStaticMethods() {
        String session = open();
        String comic = perform(200, session,
                "{'operation':'CREATE','class':'" + Comic.class.getName()
                        + "','method':'Comic(java.lang.String, java.lang.String)','arguments':['Tintin','Hergé']}")
                                .getAsJsonObject("result").get("oid").getAsString();
        JsonObject created = perform(200, session,
                "{'operation':'INVOKE_STATIC','class':'" + Book.class.getName() + "','method':'create(java.lang.String, "
                        + Shelf.class.getName() + ")','arguments':['Mensagem','$shelf']}").getAsJsonObject("result");
        assertEquals("Mensagem", created.get("label").getAsString());
        assertEquals("Hergé", slot(comic, "artist", session).getAsString());
        // the new object may be used by the next operations
        perform(200, session, "{'operation':'ADD','object':'$shelf','field':'book','value':'" + comic + "'}");
        commit(200, session);
        assertEquals(3, relationSize(null));
        assertEquals("Tintin", slot(comic, "title", null).getAsString());
        String log = auditOf(session).toString();
        assertTrue(log.contains("\"operation\":\"CREATE\"") && log.contains("Hergé"));
    }

    @Test
    public void objectsWithADeleteMethodCanBeDeleted() {
        assertTrue(get("/objects/" + book, null).get("deletable").getAsBoolean());
        assertFalse(get("/objects/" + shelf, null).get("deletable").getAsBoolean());
        String session = open();
        perform(400, session, "{'operation':'DELETE','object':'$shelf'}");
        perform(200, session, "{'operation':'DELETE','object':'$book'}");
        commit(200, session);
        assertEquals(0, relationSize(null));
        assertEquals("DELETE", lastAuditOf(session).get("operation").getAsString());
        assertTrue(lastAuditOf(session).get("oldValue").getAsString().contains("Os Maias"));
    }

    // Conflicts and timeouts

    @Test
    public void conflictingCommitIsRefused() {
        String session = open();
        set(200, session, "title", "'Mine'");
        atomic(() -> {
            FenixFramework.<Shelf> getDomainObject(shelf).setName("Theirs");
            return null;
        });
        slot(shelf, "name", session);
        assertEquals("sessionLost", commit(409, session).get("error").getAsString());
        assertEquals("Os Maias", slot(book, "title", null).getAsString());
        assertEquals("Theirs", slot(shelf, "name", null).getAsString());
        assertEquals(0, auditOf(session).size());
        // and a new session can be opened
        commit(200, open());
    }

    @Test
    public void idleSessionsAreAborted() {
        String session = open();
        set(200, session, "title", "'X'");
        EditSessions.abortIdle(60_000);
        assertEquals("X", slot(book, "title", session).getAsString());
        EditSessions.abortIdle(0);
        set(410, session, "title", "'Y'");
        assertEquals("Os Maias", slot(book, "title", null).getAsString());
    }

    @Test
    public void aSessionMovesBetweenThreads() throws Exception {
        String session = open();
        ExecutorService threads = Executors.newFixedThreadPool(4);
        try {
            for (int i = 0; i < 20; i++) {
                final int pages = i;
                threads.submit(() -> set(200, session, "pages", String.valueOf(pages))).get();
            }
            threads.submit(() -> commit(200, session)).get();
        } finally {
            threads.shutdownNow();
        }
        assertEquals(19, slot(book, "pages", null).getAsInt());
        assertEquals(20, auditOf(session).size());
    }

    // Audit log

    @Test
    public void manipulatingTheLogThroughTheBrowserIsDetected() {
        String session = open();
        set(200, session, "title", "'X'");
        commit(200, session);
        assertTrue(verifyLog().get("valid").getAsBoolean());

        String entry = lastAuditOf(session).get("oid").getAsString();
        String edit = "{'operation':'SET_SLOT','object':'" + entry + "','field':'newValue','value':";
        session = open();
        perform(200, session, edit + "'Y'}");
        commit(200, session);
        JsonObject verification = verifyLog();
        assertFalse(verification.get("valid").getAsBoolean());
        assertEquals(entry, verification.getAsJsonArray("problems").get(0).getAsJsonObject().getAsJsonObject("entry").get("oid")
                .getAsString());

        // put it back, not to disturb the other tests
        session = open();
        perform(200, session, edit + "'X'}");
        commit(200, session);
    }

}
