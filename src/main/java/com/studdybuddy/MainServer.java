package com.studdybuddy;


import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Connection;
import com.studdybuddy.protocol.Protocol;
import com.studdybuddy.server.ClientSession;
import com.studdybuddy.server.Dispatcher;
import com.studdybuddy.server.data.Database;
import com.studdybuddy.server.handlers.AssignmentHandler;
import com.studdybuddy.server.handlers.CourseHandler;
import com.studdybuddy.server.handlers.CourseMemberHandler;
import com.studdybuddy.server.handlers.GradeHandler;
import com.studdybuddy.server.handlers.OrgHandler;
import com.studdybuddy.server.handlers.OrgMemberHandler;
import com.studdybuddy.server.handlers.SubmissionBoxHandler;
import com.studdybuddy.server.handlers.SubmissionHandler;
import com.studdybuddy.server.handlers.UserHandler;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class MainServer {
    public static void main(String[] args) {
        final Database database = new Database();
        final Dispatcher dispatcher = new Dispatcher();

        final UserHandler userHandler = new UserHandler(database);
        dispatcher.register(Command.SIGNUP, userHandler::signUp);
        dispatcher.register(Command.LOGIN, userHandler::login);
        dispatcher.register(Command.LOGOUT, userHandler::logout);
        dispatcher.register(Command.SELECT_SELF, userHandler::getSelf);
        dispatcher.register(Command.SELECT_USER, userHandler::getUser);
        dispatcher.register(Command.UPDATE_USER, userHandler::updateUser);
        dispatcher.register(Command.DELETE_USER, userHandler::deleteUser);

        final OrgHandler orgHandler = new OrgHandler(database);
        dispatcher.register(Command.INSERT_ORG, orgHandler::createOrg);
        dispatcher.register(Command.SELECT_ORG, orgHandler::getOrg);
        dispatcher.register(Command.UPDATE_ORG, orgHandler::updateOrg);
        dispatcher.register(Command.DELETE_ORG, orgHandler::deleteOrg);

        final OrgMemberHandler orgMemberHandler = new OrgMemberHandler(database);
        dispatcher.register(Command.INSERT_ORG_MEMBER, orgMemberHandler::insertMember);
        dispatcher.register(Command.SELECT_ORG_MEMBER, orgMemberHandler::selectMember);
        dispatcher.register(Command.UPDATE_ORG_MEMBER, orgMemberHandler::updateMember);
        dispatcher.register(Command.DELETE_ORG_MEMBER, orgMemberHandler::deleteMember);
        dispatcher.register(Command.ACCEPT_ORG_MEMBERSHIP, orgMemberHandler::acceptMembership);

        final CourseHandler courseHandler = new CourseHandler(database);
        dispatcher.register(Command.INSERT_COURSE, courseHandler::insertCourse);
        dispatcher.register(Command.SELECT_COURSE, courseHandler::selectCourse);
        dispatcher.register(Command.UPDATE_COURSE, courseHandler::updateCourse);
        dispatcher.register(Command.DELETE_COURSE, courseHandler::deleteCourse);

        final CourseMemberHandler courseMemberHandler = new CourseMemberHandler(database);
        dispatcher.register(Command.INSERT_COURSE_MEMBER, courseMemberHandler::insertMember);
        dispatcher.register(Command.SELECT_COURSE_MEMBER, courseMemberHandler::selectMember);
        dispatcher.register(Command.UPDATE_COURSE_MEMBER, courseMemberHandler::updateMember);
        dispatcher.register(Command.DELETE_COURSE_MEMBER, courseMemberHandler::deleteMember);
        dispatcher.register(Command.ACCEPT_COURSE_MEMBERSHIP, courseMemberHandler::acceptMembership);

        final AssignmentHandler assignmentHandler = new AssignmentHandler(database);
        dispatcher.register(Command.INSERT_ASSIGNMENT, assignmentHandler::insertAssignment);
        dispatcher.register(Command.SELECT_ASSIGNMENT, assignmentHandler::selectAssignment);
        dispatcher.register(Command.UPDATE_ASSIGNMENT, assignmentHandler::updateAssignment);
        dispatcher.register(Command.DELETE_ASSIGNMENT, assignmentHandler::deleteAssignment);

        final SubmissionBoxHandler submissionBoxHandler = new SubmissionBoxHandler(database);
        dispatcher.register(Command.INSERT_SUBMISSION_BOX, submissionBoxHandler::insertBox);
        dispatcher.register(Command.SELECT_SUBMISSION_BOX, submissionBoxHandler::selectBox);
        dispatcher.register(Command.UPDATE_SUBMISSION_BOX, submissionBoxHandler::updateBox);
        dispatcher.register(Command.DELETE_SUBMISSION_BOX, submissionBoxHandler::deleteBox);
        dispatcher.register(Command.DISTRIBUTE_SUBMISSION_BOXES, submissionBoxHandler::distributeBoxes);

        final SubmissionHandler submissionHandler = new SubmissionHandler(database);
        dispatcher.register(Command.INSERT_SUBMISSION, submissionHandler::insertSubmission);
        dispatcher.register(Command.SELECT_SUBMISSION, submissionHandler::selectSubmission);
        dispatcher.register(Command.DELETE_SUBMISSION, submissionHandler::deleteSubmission);

        final GradeHandler gradeHandler = new GradeHandler(database);
        dispatcher.register(Command.INSERT_GRADE, gradeHandler::insertGrade);
        dispatcher.register(Command.SELECT_GRADE, gradeHandler::selectGrade);
        dispatcher.register(Command.UPDATE_GRADE, gradeHandler::updateGrade);
        dispatcher.register(Command.DELETE_GRADE, gradeHandler::deleteGrade);

        try (final ServerSocket server = new ServerSocket(Protocol.PORT)) {
            System.out.println("Listening on port " + Protocol.PORT);
            while (true) {
                final Socket socket = server.accept();
                try {
                    socket.setSoTimeout((int) Protocol.CONNECTION_TIMEOUT_MILLIS);
                    Thread.startVirtualThread(new ClientSession(Connection.server(socket), dispatcher));
                } catch (IOException e) {
                    socket.close();
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
