package com.studdybuddy;

import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static com.studdybuddy.TestServer.userId;
import static org.junit.jupiter.api.Assertions.assertEquals;

class OrganizationTest {
    private TestServer server;
    private Session owner;
    private Session alice;
    private long orgId;

    @BeforeEach
    void setUp() {
        server = new TestServer();
        owner = server.user("owner");
        alice = server.user("alice");
        orgId = server.id(owner, "insert_org name=School");
    }

    @Test
    void creatorOwnsTheOrganization() {
        assertEquals(userId(owner), server.ok(owner, "select_org id=" + orgId).get("ownerId").getAsLong());
        assertEquals("OWNER", server.ok(owner, "select_org_member").get("role").getAsString());
    }

    @Test
    void inviteThenAccept() {
        final long aliceId = server.ok(owner, "select_user username=alice").get("id").getAsLong();
        server.ok(owner, "insert_org_member orgId=" + orgId + " userId=" + aliceId + " role=ADMIN");
        assertEquals("INVITED", server.ok(alice, "select_org_member").get("status").getAsString());
        assertEquals("ACTIVE", server.ok(alice, "accept_org_membership orgId=" + orgId).get("status").getAsString());
        assertEquals(2, server.list(alice, "select_org_member orgId=" + orgId).size());
    }

    @Test
    void outsidersCannotManageOrList() {
        assertEquals(Status.FORBIDDEN, server.status(alice, "insert_org_member orgId=" + orgId + " userId=" + userId(alice) + " role=STUDENT"));
        assertEquals(Status.FORBIDDEN, server.status(alice, "select_org_member orgId=" + orgId));
    }

    @Test
    void ownershipTransfers() {
        final long membership = server.id(owner, "insert_org_member orgId=" + orgId + " userId=" + userId(alice) + " role=TEACHER status=ACTIVE");
        server.ok(owner, "update_org_member id=" + membership + " role=OWNER");
        assertEquals(userId(alice), server.ok(alice, "select_org id=" + orgId).get("ownerId").getAsLong());
        assertEquals("ADMIN", server.ok(owner, "select_org_member").get("role").getAsString());
    }

    @Test
    void ownerCannotLeaveOrDeleteAccount() {
        final long ownerMembership = server.ok(owner, "select_org_member").get("id").getAsLong();
        assertEquals(Status.FORBIDDEN, server.status(owner, "delete_org_member id=" + ownerMembership));
        assertEquals(Status.FORBIDDEN, server.status(owner, "delete_user"));
    }
}
