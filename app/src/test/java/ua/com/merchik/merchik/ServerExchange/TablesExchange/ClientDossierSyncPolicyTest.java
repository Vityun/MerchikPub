package ua.com.merchik.merchik.ServerExchange.TablesExchange;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import ua.com.merchik.merchik.data.Database.Room.ClientDossierSDB;
import ua.com.merchik.merchik.data.Database.Room.SynchronizationCursorSDB;

import static org.junit.Assert.*;
import static ua.com.merchik.merchik.ServerExchange.TablesExchange.ClientDossierSyncPolicy.*;

public class ClientDossierSyncPolicyTest {
    private static ClientDossierSDB row(String change) {
        ClientDossierSDB row = new ClientDossierSDB();
        row.dtChange = change;
        return row;
    }

    @Test public void firstRequestAndReplayAreBasedOnServerChangesNotPhoneTime() {
        String scope = FilteredSyncPolicy.accountScope(17, "all");
        assertEquals(0, from(null, true));
        SynchronizationCursorSDB saved = checkpoint(scope, null, Arrays.asList(row("7000"), row("3000")));
        assertEquals("data_list/client_dosie", saved.resource);
        assertEquals(scope, saved.scope);
        assertEquals(7000, saved.vpi);
        long replayFrom = from(saved, true);
        assertEquals(6880, replayFrom);
        JsonObject req = ReferenceSyncPolicy.request(ReferenceSyncPolicy.Table.CLIENT_DOSSIER, replayFrom);
        assertEquals("client_dosie", req.get("act").getAsString());
        assertEquals("6880", req.get("dt_change_from").getAsString());
        assertEquals(0, from(saved, false));
        assertEquals(7000, checkpoint(scope, saved, Arrays.asList(row("6885"), row("7000"))).vpi);
        assertEquals(7100, checkpoint(scope, saved, Arrays.asList(row("6990"), row("7100"))).vpi);
    }

    @Test public void emptyOrUnversionedHistoryDoesNotCreateACheckpoint() {
        assertNull(checkpoint("a", null, Collections.emptyList()));
        assertNull(checkpoint("a", null, Arrays.asList(row("0"), row(null), row("0000-00-00 00:00:00"))));
        SynchronizationCursorSDB prior = checkpoint("a", null, Collections.singletonList(row("300")));
        assertNull(checkpoint("a", prior, Collections.emptyList()));
        assertEquals(300, prior.vpi);
        assertEquals(300, checkpoint("a", prior, Collections.singletonList(row("0"))).vpi);
    }

    @Test public void rejectsABadDateInsteadOfCheckpointingPartOfTheBatch() {
        assertThrows(RuntimeException.class, () -> checkpoint("a", null, Arrays.asList(row("7000"), row("garbage"))));
        assertThrows(RuntimeException.class, () -> checkpoint("a", null, Collections.singletonList(row("-1"))));
        assertEquals(1704067200L, checkpoint("a", null, Collections.singletonList(row("2024-01-01 02:00:00"))).vpi);
    }

    @Test public void failedResponsesAndInvalidIdsCannotBeProcessed() {
        for (String json : new String[]{"{\"state\":false,\"list\":[]}", "{\"state\":true,\"error\":\"failed\",\"list\":[]}",
                "{\"state\":true,\"auth\":0,\"list\":[]}", "{\"state\":1,\"need_auth\":1,\"list\":[]}",
                "{\"state\":true,\"list\":[{\"ID\":\"0\"}]}", "{\"state\":true,\"list\":[{\"ID\":\"1\"},{\"ID\":\"1\"}]}"}) {
            assertThrows(IllegalArgumentException.class, () -> rows(JsonParser.parseString(json).getAsJsonObject()));
        }
        assertTrue(rows(JsonParser.parseString("{\"state\":\"1\",\"list\":[]}").getAsJsonObject()).isEmpty());
    }
}
