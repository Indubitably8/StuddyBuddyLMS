package com.studdybuddy.server.data;

import com.studdybuddy.model.MembershipStatus;
import com.studdybuddy.model.OrgMembership;
import com.studdybuddy.model.OrgRole;
import com.studdybuddy.model.Organization;
import com.studdybuddy.model.User;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class OrgMemberRepository implements Repository<OrgMembership> {
    private final AtomicLong ID_GENERATOR = new AtomicLong(0);
    private final List<OrgMembership> members = new ArrayList<>();

    public synchronized List<OrgMembership> all() {
        return List.copyOf(members);
    }

    public long nextId() {
        return ID_GENERATOR.get();
    }

    public synchronized void restoreIds(long saved) {
        long next = saved;
        for (OrgMembership member : members) next = Math.max(next, member.id + 1);
        ID_GENERATOR.set(next);
    }

    @Override
    public synchronized OrgMembership findById(long id) {
        for (OrgMembership member : members) {
            if (member.id == id) {
                return member;
            }
        }
        return null;
    }

    public synchronized List<OrgMembership> findByUser(User user) {
        final List<OrgMembership> result = new ArrayList<>();
        for (OrgMembership member : members) {
            if (member.getUser().id == user.id) {
                result.add(member);
            }
        }
        return result;
    }

    public synchronized OrgMembership createMember(Organization organization, User user, OrgRole role, MembershipStatus status) {
        if (organization.getMembership(user) != null) return null;
        final OrgMembership member = new OrgMembership(ID_GENERATOR.getAndIncrement(), organization, user, role, status);
        members.add(member);
        organization.addMember(member);
        return member;
    }

    public synchronized void transferOwnership(OrgMembership from, OrgMembership to) {
        if (from == to) return;
        from.update(OrgRole.ADMIN, null);
        to.update(OrgRole.OWNER, null);
    }

    @Override
    public synchronized OrgMembership insert(OrgMembership entity) {
        if (findById(entity.id) != null) return null;
        members.add(entity);
        entity.getOrganization().addMember(entity);
        return entity;
    }

    @Override
    public synchronized OrgMembership update(OrgMembership entity) {
        final OrgMembership member = findById(entity.id);
        if (member == null) return null;
        return member.update(entity);
    }

    @Override
    public synchronized OrgMembership delete(OrgMembership entity) {
        final OrgMembership member = findById(entity.id);
        if (member == null) return null;
        members.remove(member);
        member.getOrganization().removeMember(member);
        return member;
    }
}
