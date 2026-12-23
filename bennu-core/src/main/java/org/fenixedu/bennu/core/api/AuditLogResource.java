package org.fenixedu.bennu.core.api;

import java.util.List;

import javax.ws.rs.DefaultValue;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;

import org.fenixedu.bennu.core.domain.AuditLogEntry;
import org.fenixedu.bennu.core.domain.AuditLogEntry.Verification;
import org.fenixedu.bennu.core.groups.Group;
import org.fenixedu.bennu.core.rest.BennuRestResource;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * The audit log, for managers.
 */
@Path("/bennu-core/audit-log")
@Produces(MediaType.APPLICATION_JSON)
public class AuditLogResource extends BennuRestResource {

    /**
     * The most recent entries, newest first.
     *
     * @param before
     *            only the entries older than this sequence number, to get the next page
     */
    @GET
    public JsonObject entries(@QueryParam("before") Long before, @QueryParam("limit") @DefaultValue("50") int limit,
            @QueryParam("object") String object, @QueryParam("username") String username, @QueryParam("context") String context) {
        accessControl(Group.managers());
        int pageSize = Math.max(1, Math.min(limit, 200));
        // one more, to know if there is another page
        List<AuditLogEntry> entries = AuditLogEntry.latest(before, pageSize + 1,
                entry -> matches(object, entry.getObjectId()) && matches(username, entry.getUsername())
                        && matches(context, entry.getContext()));
        JsonObject json = new JsonObject();
        json.add("items", entries.stream().limit(pageSize).map(AuditLogResource::json).collect(JsonArray::new, JsonArray::add,
                JsonArray::addAll));
        json.addProperty("hasMore", entries.size() > pageSize);
        return json;
    }

    private static boolean matches(String expected, String value) {
        return expected == null || expected.isEmpty() || expected.equals(value);
    }

    /** Checks the integrity of the whole log. */
    @GET
    @Path("/verification")
    public JsonObject verify() {
        accessControl(Group.managers());
        Verification verification = AuditLogEntry.verify();
        JsonObject json = new JsonObject();
        json.addProperty("valid", verification.isValid());
        json.addProperty("entryCount", verification.getEntryCount());
        json.addProperty("lastChecksum", verification.getLastChecksum());
        json.add("problems", verification.getProblems().stream().map(problem -> {
            JsonObject problemJson = new JsonObject();
            problemJson.addProperty("type", problem.getType().name());
            problemJson.add("entry", json(problem.getEntry()));
            return problemJson;
        }).collect(JsonArray::new, JsonArray::add, JsonArray::addAll));
        return json;
    }

    private static JsonObject json(AuditLogEntry entry) {
        JsonObject json = new JsonObject();
        json.addProperty("oid", entry.getExternalId());
        json.addProperty("sequenceNumber", entry.getSequenceNumber());
        json.addProperty("recordedAt", entry.getRecordedAt().toString());
        json.addProperty("username", entry.getUsername());
        json.addProperty("object", entry.getObjectId());
        json.addProperty("type", entry.getObjectType());
        json.addProperty("operation", entry.getOperation());
        json.addProperty("field", entry.getField());
        json.addProperty("oldValue", entry.getOldValue());
        json.addProperty("newValue", entry.getNewValue());
        json.addProperty("context", entry.getContext());
        json.addProperty("checksum", entry.getChecksum());
        return json;
    }

}
