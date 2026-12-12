package com.studdybuddy.server.data;

import com.studdybuddy.model.Assignment;
import com.studdybuddy.model.Course;
import com.studdybuddy.model.CourseMembership;
import com.studdybuddy.model.CourseRole;
import com.studdybuddy.model.MembershipStatus;
import com.studdybuddy.model.OrgMembership;
import com.studdybuddy.model.OrgRole;
import com.studdybuddy.model.Organization;
import com.studdybuddy.model.SubmissionBox;
import com.studdybuddy.model.User;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class CourseMemberRepository implements Repository<CourseMembership> {
    private final AtomicLong ID_GENERATOR = new AtomicLong(0);
    private final List<CourseMembership> members = new ArrayList<>();

    public synchronized List<CourseMembership> all() {
        return List.copyOf(members);
    }

    public long nextId() {
        return ID_GENERATOR.get();
    }

    public synchronized void restoreIds(long saved) {
        long next = saved;
        for (CourseMembership member : members) next = Math.max(next, member.id + 1);
        ID_GENERATOR.set(next);
    }

    @Override
    public synchronized CourseMembership findById(long id) {
        for (CourseMembership member : members) {
            if (member.id == id) {
                return member;
            }
        }
        return null;
    }

    public synchronized List<CourseMembership> findByUser(User user) {
        final List<CourseMembership> result = new ArrayList<>();
        for (CourseMembership member : members) {
            if (member.getUser().id == user.id) {
                result.add(member);
            }
        }
        return result;
    }

    public CourseMembership createMember(Course course, User user, CourseRole role, MembershipStatus status) {
        return createMember(course, user, role, status, false);
    }

    public synchronized CourseMembership createMember(Course course, User user, CourseRole role, MembershipStatus status, boolean secret) {
        if (course.getMembership(user) != null) return null;
        final CourseMembership member = new CourseMembership(ID_GENERATOR.getAndIncrement(), course, user, role, status, secret);
        members.add(member);
        course.addMember(member);
        return member;
    }

    public synchronized void addOverseers(Course course) {
        for (OrgMembership orgMember : course.getOrganization().getMembers()) {
            if (isActiveManager(orgMember)) {
                createMember(course, orgMember.getUser(), CourseRole.OVERSEER, MembershipStatus.ACTIVE, true);
            }
        }
    }

    public synchronized void syncOverseer(Organization organization, User user) {
        final OrgMembership orgMember = organization.getMembership(user);
        if (orgMember == null || orgMember.getStatus() != MembershipStatus.ACTIVE) {
            passOwnedCourses(organization, user);
        }
        final boolean manager = isActiveManager(orgMember);
        for (Course course : organization.getCourses()) {
            final CourseMembership member = course.getMembership(user);
            if (manager && member == null) {
                createMember(course, user, CourseRole.OVERSEER, MembershipStatus.ACTIVE, true);
            } else if (!manager && member != null && member.getRole() == CourseRole.OVERSEER) {
                delete(member);
            }
        }
    }

    public synchronized void removeFromOrg(Organization organization, User user) {
        passOwnedCourses(organization, user);
        for (Course course : organization.getCourses()) {
            final CourseMembership member = course.getMembership(user);
            if (member != null) delete(member);
        }
    }

    public synchronized void transferOwnership(CourseMembership from, CourseMembership to) {
        if (from == to) return;
        from.update(CourseRole.TEACHER, null, null);
        to.update(CourseRole.OWNER, null, false);
    }

    public synchronized void passOwnedCourses(Organization organization, User user) {
        final User orgOwner = organization.getOwner();
        if (orgOwner == null || orgOwner.id == user.id) return;
        for (Course course : organization.getCourses()) {
            if (!course.isOwnedBy(user)) continue;
            final CourseMembership member = course.getMembership(user);
            CourseMembership heir = course.getMembership(orgOwner);
            if (heir == null) heir = createMember(course, orgOwner, CourseRole.OWNER, MembershipStatus.ACTIVE);
            heir.update(null, MembershipStatus.ACTIVE, null);
            transferOwnership(member, heir);
        }
    }

    private static boolean isActiveManager(OrgMembership orgMember) {
        return orgMember != null
                && orgMember.getStatus() == MembershipStatus.ACTIVE
                && orgMember.getRole().isAtLeast(OrgRole.ADMIN);
    }

    @Override
    public synchronized CourseMembership insert(CourseMembership entity) {
        if (findById(entity.id) != null) return null;
        members.add(entity);
        entity.getCourse().addMember(entity);
        return entity;
    }

    @Override
    public synchronized CourseMembership update(CourseMembership entity) {
        final CourseMembership member = findById(entity.id);
        if (member == null) return null;
        return member.update(entity);
    }

    @Override
    public synchronized CourseMembership delete(CourseMembership entity) {
        final CourseMembership member = findById(entity.id);
        if (member == null) return null;
        members.remove(member);
        member.getCourse().removeMember(member);
        for (Assignment assignment : member.getCourse().getAssignments()) {
            for (SubmissionBox submissionBox : assignment.getSubmissionBoxes()) {
                if (submissionBox.hasUser(member.getUser())) submissionBox.removeUser(member.getUser());
            }
        }
        return member;
    }
}
