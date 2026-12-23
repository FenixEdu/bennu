package org.fenixedu.bennu.core.api;

import java.util.function.Supplier;

import javax.ws.rs.Consumes;
import javax.ws.rs.DELETE;
import javax.ws.rs.DefaultValue;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.Response.Status;

import org.fenixedu.bennu.core.domain.User;
import org.fenixedu.bennu.core.domainbrowser.ClassInspector;
import org.fenixedu.bennu.core.domainbrowser.EditSession;
import org.fenixedu.bennu.core.domainbrowser.EditSession.OperationFailedException;
import org.fenixedu.bennu.core.domainbrowser.EditSession.SessionLostException;
import org.fenixedu.bennu.core.domainbrowser.EditSession.UnconfirmedFailuresException;
import org.fenixedu.bennu.core.domainbrowser.EditSessions;
import org.fenixedu.bennu.core.domainbrowser.ObjectInspector;
import org.fenixedu.bennu.core.groups.Group;
import org.fenixedu.bennu.core.rest.BennuRestResource;
import org.fenixedu.bennu.core.util.CoreConfiguration;
import org.fenixedu.commons.i18n.I18N;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;

import pt.ist.fenixframework.DomainObject;
import pt.ist.fenixframework.FenixFramework;

/**
 * Navigation and edition of domain objects, for managers.
 *
 * Changes are made within an edit session. The methods that read objects accept the id of the session, to see its uncommitted
 * changes.
 *
 * The JSON is returned as text because the JSON writer of the REST API leaves out nulls, which would change the values shown (and
 * then saved) by the interface.
 */
@Path("/bennu-core/domain-browser")
@Produces(MediaType.APPLICATION_JSON)
public class DomainBrowserResource extends BennuRestResource {

    /** Not one of the constants of JAX-RS: the request is fine, but the object refused it. */
    private static final int UNPROCESSABLE_ENTITY = 422;

    @GET
    public String start() {
        User user = manager();
        JsonObject json = new JsonObject();
        json.addProperty("root", FenixFramework.getDomainRoot().getExternalId());
        json.addProperty("username", user.getUsername());
        json.addProperty("name", user.getDisplayName());
        json.addProperty("avatarUrl", user.getProfile() == null ? null : user.getProfile().getAvatarUrl());
        json.addProperty("locale", I18N.getLocale().toLanguageTag());
        JsonArray locales = new JsonArray();
        CoreConfiguration.supportedLocales().forEach(locale -> {
            JsonObject language = new JsonObject();
            language.addProperty("tag", locale.toLanguageTag());
            String name = locale.getDisplayLanguage(locale);
            language.addProperty("name", name.substring(0, 1).toUpperCase(locale) + name.substring(1));
            locales.add(language);
        });
        json.add("supportedLocales", locales);
        json.add("session", EditSessions.find(user).<JsonElement> map(EditSession::json).orElse(JsonNull.INSTANCE));
        return json.toString();
    }

    // Classes

    @GET
    @Path("/classes")
    public String classes(@QueryParam("query") String query) {
        manager();
        return ClassInspector.search(query).toString();
    }

    @GET
    @Path("/classes/{name}")
    public String describeClass(@PathParam("name") String name) {
        manager();
        return ClassInspector.describe(name).orElseThrow(() -> error(Status.NOT_FOUND.getStatusCode(), "notFound", null))
                .toString();
    }

    // Objects

    @GET
    @Path("/objects/{oid}")
    public String viewObject(@PathParam("oid") String oid, @QueryParam("session") String session) {
        return read(session, () -> ObjectInspector.describe(object(oid)).toString());
    }

    @GET
    @Path("/objects/{oid}/methods")
    public String methods(@PathParam("oid") String oid, @QueryParam("session") String session) {
        return read(session, () -> ObjectInspector.methods(object(oid)).toString());
    }

    @GET
    @Path("/objects/{oid}/slots/{slot}/content")
    @Produces(MediaType.APPLICATION_OCTET_STREAM)
    public Response content(@PathParam("oid") String oid, @PathParam("slot") String slot, @QueryParam("session") String session) {
        byte[] content = read(session, () -> ObjectInspector.binaryContent(object(oid), slot)
                .orElseThrow(() -> error(Status.NOT_FOUND.getStatusCode(), "notFound", null)));
        return Response.ok(content).header("Content-Disposition", "attachment; filename=\"" + oid + "-" + slot + "\"").build();
    }

    @GET
    @Path("/objects/{oid}/relations/{role}")
    public String relation(@PathParam("oid") String oid, @PathParam("role") String role, @QueryParam("query") String query,
            @QueryParam("skip") @DefaultValue("0") int skip, @QueryParam("limit") @DefaultValue("25") int limit,
            @QueryParam("session") String session) {
        return read(session, () -> ObjectInspector.relation(object(oid), role, query, Math.max(0, skip),
                Math.max(1, Math.min(limit, 200))).toString());
    }

    @GET
    @Path("/objects/{oid}/relations/{role}/count")
    public String relationCount(@PathParam("oid") String oid, @PathParam("role") String role,
            @QueryParam("session") String session) {
        return read(session, () -> {
            JsonObject json = new JsonObject();
            json.addProperty("name", role);
            json.addProperty("size", ObjectInspector.relationSize(object(oid), role));
            return json.toString();
        });
    }

    // Edit session

    @POST
    @Path("/session")
    public String openSession() {
        return EditSessions.open(manager()).json().toString();
    }

    /**
     * Performs one operation. The body has its {@code operation} and what it needs: {@code object} or {@code class},
     * {@code field}, {@code value}, {@code method} and {@code arguments}.
     *
     * @return the updated session and, for invocations, the result
     */
    @POST
    @Path("/session/{id}/operations")
    @Consumes(MediaType.APPLICATION_JSON)
    public String perform(@PathParam("id") String id, JsonElement body) {
        EditSession session = session(manager(), id);
        JsonObject json = new JsonObject();
        try {
            json.add("result", perform(session, body.getAsJsonObject()));
        } catch (OperationFailedException e) {
            throw error(UNPROCESSABLE_ENTITY, "operationFailed", e.getMessage(), session);
        } catch (SessionLostException e) {
            throw sessionLost(e, session);
        } catch (IllegalArgumentException | IllegalStateException | ClassCastException e) {
            throw error(Status.BAD_REQUEST.getStatusCode(), "invalid", e.getMessage(), session);
        }
        json.add("session", session.json());
        return json.toString();
    }

    private JsonElement perform(EditSession session, JsonObject body) {
        String object = string(body, "object");
        String field = string(body, "field");
        JsonArray arguments = body.has("arguments") ? body.getAsJsonArray("arguments") : new JsonArray();
        switch (String.valueOf(string(body, "operation"))) {
        case "SET_SLOT":
            session.setSlot(object, field, body.get("value"));
            return JsonNull.INSTANCE;
        case "SET_RELATION":
            session.setRelation(object, field, string(body, "value"));
            return JsonNull.INSTANCE;
        case "ADD":
            session.addToRelation(object, field, string(body, "value"));
            return JsonNull.INSTANCE;
        case "REMOVE":
            session.removeFromRelation(object, field, string(body, "value"));
            return JsonNull.INSTANCE;
        case "INVOKE":
            return session.invoke(object, string(body, "method"), arguments);
        case "INVOKE_STATIC":
            return session.invokeStatic(string(body, "class"), string(body, "method"), arguments);
        case "CREATE":
            return session.create(string(body, "class"), string(body, "method"), arguments);
        case "DELETE":
            session.delete(object);
            return JsonNull.INSTANCE;
        default:
            throw new IllegalArgumentException("Unknown operation");
        }
    }

    private static String string(JsonObject body, String name) {
        JsonElement value = body.get(name);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }

    @POST
    @Path("/session/{id}/commit")
    public String commit(@PathParam("id") String id, @QueryParam("acceptFailures") boolean acceptFailures) {
        EditSession session = session(manager(), id);
        try {
            session.commit(acceptFailures);
            return session.json().toString();
        } catch (UnconfirmedFailuresException e) {
            throw error(Status.CONFLICT.getStatusCode(), "unconfirmedFailures", null, session);
        } catch (SessionLostException e) {
            throw sessionLost(e, session);
        }
    }

    @DELETE
    @Path("/session/{id}")
    public String abort(@PathParam("id") String id) {
        EditSession session = session(manager(), id);
        session.abort();
        return session.json().toString();
    }

    // Support

    private User manager() {
        return accessControl(Group.managers());
    }

    private DomainObject object(String oid) {
        return ObjectInspector.find(oid).orElseThrow(() -> error(Status.NOT_FOUND.getStatusCode(), "notFound", null));
    }

    private EditSession session(User user, String id) {
        return EditSessions.find(user, id).orElseThrow(() -> error(Status.GONE.getStatusCode(), "sessionNotFound", null));
    }

    private <T> T read(String sessionId, Supplier<T> reader) {
        User user = manager();
        EditSession session = sessionId == null ? null : session(user, sessionId);
        try {
            return session == null ? reader.get() : session.call(reader);
        } catch (SessionLostException e) {
            throw sessionLost(e, session);
        } catch (IllegalArgumentException e) {
            throw error(Status.BAD_REQUEST.getStatusCode(), "invalid", e.getMessage());
        }
    }

    private static WebApplicationException sessionLost(SessionLostException e, EditSession session) {
        return error(Status.CONFLICT.getStatusCode(), "sessionLost", e.getMessage(), session);
    }

    private static WebApplicationException error(int status, String code, String message) {
        return error(status, code, message, null);
    }

    /** The code tells the interface which text to show, and the message has the details. */
    private static WebApplicationException error(int status, String code, String message, EditSession session) {
        JsonObject json = new JsonObject();
        json.addProperty("error", code);
        json.addProperty("message", message);
        if (session != null) {
            json.add("session", session.json());
        }
        return new WebApplicationException(
                Response.status(status).type(MediaType.APPLICATION_JSON_TYPE).entity(json.toString()).build());
    }

}
