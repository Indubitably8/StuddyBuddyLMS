package com.studdybuddy.server.data;

import com.studdybuddy.model.Course;
import com.studdybuddy.model.OrgMembership;
import com.studdybuddy.model.Organization;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public class OrgRepository implements Repository<Organization> {
    private final AtomicLong ID_GENERATOR = new AtomicLong(0);
    private final List<Organization> organizations = new ArrayList<>();
    private final OrgMemberRepository orgMemberRepository;
    private final CourseRepository courseRepository;

    public OrgRepository(OrgMemberRepository orgMemberRepository, CourseRepository courseRepository) {
        this.orgMemberRepository = orgMemberRepository;
        this.courseRepository = courseRepository;
    }

    public synchronized List<Organization> all() {
        return List.copyOf(organizations);
    }

    public long nextId() {
        return ID_GENERATOR.get();
    }

    public synchronized void restoreIds(long saved) {
        long next = saved;
        for (Organization organization : organizations) next = Math.max(next, organization.id + 1);
        ID_GENERATOR.set(next);
    }

    @Override
    public synchronized Organization findById(long id) {
        for (Organization organization : organizations) {
            if (organization.id == id) {
                return organization;
            }
        }
        return null;
    }

    @Override
    public Organization insert(Organization entity) {
        for (Organization organization : organizations) {
            if (organization.id == entity.id) {
                return null;
            }
        }
        organizations.add(entity);
        return entity;
    }

    public synchronized Organization createOrganization(String name) {
        if (name == null || name.isEmpty()) throw new IllegalArgumentException("Missing name.");
        final Organization organization = new Organization(ID_GENERATOR.getAndIncrement(), name);
        organizations.add(organization);
        return organization;
    }

    @Override
    public Organization update(Organization entity) {
        for (Organization organization : organizations) {
            if (organization.id == entity.id) {
                return organization.update(entity);
            }
        }
        return null;
    }

    @Override
    public Organization delete(Organization entity) {
        for (Organization organization : organizations) {
            if (organization.id == entity.id) {
                organizations.remove(organization);
                for (OrgMembership member : organization.getMembers()) orgMemberRepository.delete(member);
                for (Course course : organization.getCourses()) courseRepository.delete(course);
                return organization;
            }
        }
        return null;
    }
}
