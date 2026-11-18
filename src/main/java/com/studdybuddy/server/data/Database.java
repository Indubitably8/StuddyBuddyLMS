package com.studdybuddy.server.data;

public class Database {
    public final UserRepository userRepository = new UserRepository();
    public final GradeRepository gradeRepository = new GradeRepository();
    public final SubmissionRepository submissionRepository = new SubmissionRepository(gradeRepository);
    public final SubmissionBoxRepository submissionBoxRepository = new SubmissionBoxRepository(submissionRepository);
    public final AssignmentRepository assignmentRepository = new AssignmentRepository(submissionBoxRepository);
    public final CourseMemberRepository courseMemberRepository = new CourseMemberRepository();
    public final CourseRepository courseRepository = new CourseRepository(courseMemberRepository, assignmentRepository);
    public final OrgMemberRepository orgMemberRepository = new OrgMemberRepository();
    public final OrgRepository orgRepository = new OrgRepository(orgMemberRepository, courseRepository);
}
