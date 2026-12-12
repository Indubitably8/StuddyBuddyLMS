package com.studdybuddy;

import com.google.gson.JsonObject;
import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.protocol.Request;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProtocolTest {
    @Test
    void everyCommandIsFoundByItsId() {
        for (Command command : Command.values()) assertEquals(command, Command.fromId(command.id));
    }

    @Test
    void fileNamesAreChecked() {
        for (String good : new String[] {"essay.pdf", "Essay (1).pdf", "my_notes-v2.txt", "README", "console.log"}) {
            assertTrue(Protocol.isValidFileName(good), good);
        }
        for (String bad : new String[] {"", ".hidden", "../x", "a/b", "a\\b", "a:b", "CON", "nul.txt", "Com1.pdf", "trailing.", "trailing ", "x".repeat(121), null}) {
            assertFalse(Protocol.isValidFileName(bad), String.valueOf(bad));
        }
    }

    @Test
    void cliParsesValueTypes() {
        final Request request = MainClient.parse("insert_course orgId=3 name=\"Intro to Math\" secret=true userIds=[1, 2]");
        final JsonObject data = request.data().getAsJsonObject();
        assertEquals(Command.INSERT_COURSE, request.command());
        assertEquals(3, data.get("orgId").getAsLong());
        assertEquals("Intro to Math", data.get("name").getAsString());
        assertTrue(data.get("secret").getAsBoolean());
        assertEquals(2, data.get("userIds").getAsJsonArray().size());
    }

    @Test
    void cliRejectsBadInput() {
        assertThrows(IllegalArgumentException.class, () -> MainClient.parse("not_a_command"));
        assertThrows(IllegalArgumentException.class, () -> MainClient.parse("login username"));
        assertThrows(IllegalArgumentException.class, () -> MainClient.parse("login username=\"unclosed"));
    }

    @Test
    void requiredFieldsAreReported() {
        final Request request = MainClient.parse("select_user");
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> request.field("id"));
        assertEquals("Missing id.", error.getMessage());
        assertThrows(IllegalArgumentException.class, () -> request.array("userIds"));
    }
}
