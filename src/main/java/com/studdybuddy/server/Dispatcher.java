package com.studdybuddy.server;

import com.google.gson.JsonParseException;
import com.studdybuddy.protocol.Command;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.protocol.Response;
import com.studdybuddy.protocol.Status;
import com.studdybuddy.server.data.Database;
import com.studdybuddy.server.data.FileStore;
import com.studdybuddy.server.handlers.AssignmentHandler;
import com.studdybuddy.server.handlers.ConnectionHandler;
import com.studdybuddy.server.handlers.CourseHandler;
import com.studdybuddy.server.handlers.CourseMemberHandler;
import com.studdybuddy.server.handlers.GradeHandler;
import com.studdybuddy.server.handlers.OrgHandler;
import com.studdybuddy.server.handlers.OrgMemberHandler;
import com.studdybuddy.server.handlers.SubmissionBoxHandler;
import com.studdybuddy.server.handlers.SubmissionHandler;
import com.studdybuddy.server.handlers.UserHandler;

import java.util.EnumMap;
import java.util.Map;

public class Dispatcher {
    private final Map<Command, Handler> handlers = new EnumMap<>(Command.class);
    private final Database database;

    private Dispatcher(Database database) {
        this.database = database;
    }

    public static Dispatcher create(Database database) {
        final Dispatcher dispatcher = new Dispatcher(database);

        final ConnectionHandler connectionHandler = new ConnectionHandler();
        dispatcher.register(Command.CONNECT, connectionHandler::connect);
        dispatcher.register(Command.PING, connectionHandler::ping);
        dispatcher.register(Command.DISCONNECT, connectionHandler::disconnect);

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
        dispatcher.register(Command.UPLOAD_ASSIGNMENT_FILE, assignmentHandler::uploadFile);
        dispatcher.register(Command.DOWNLOAD_ASSIGNMENT_FILE, assignmentHandler::downloadFile);
        dispatcher.register(Command.DELETE_ASSIGNMENT_FILE, assignmentHandler::deleteFile);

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
        dispatcher.register(Command.UPLOAD_SUBMISSION_FILE, submissionHandler::uploadFile);
        dispatcher.register(Command.DOWNLOAD_SUBMISSION_FILE, submissionHandler::downloadFile);
        dispatcher.register(Command.DELETE_SUBMISSION_FILE, submissionHandler::deleteFile);

        final GradeHandler gradeHandler = new GradeHandler(database);
        dispatcher.register(Command.INSERT_GRADE, gradeHandler::insertGrade);
        dispatcher.register(Command.SELECT_GRADE, gradeHandler::selectGrade);
        dispatcher.register(Command.UPDATE_GRADE, gradeHandler::updateGrade);
        dispatcher.register(Command.DELETE_GRADE, gradeHandler::deleteGrade);

        return dispatcher;
    }

    public FileStore fileStore() {
        return database.fileStore;
    }

    public void register(Command command, Handler handler) {
        handlers.put(command, handler);
    }

    public Response dispatch(Session session, Request request) {
        final Handler handler = handlers.get(request.command());
        if (handler == null) {
            return Response.error(request, Status.BAD_REQUEST, "Unsupported command.");
        }
        if (request.command() != Command.CONNECT && !session.isConnected()) {
            return Response.error(request, Status.UNAUTHORIZED, "Not connected.");
        }
        try {
            if (!request.command().isMutating) return handler.handle(session, request);
            synchronized (database) {
                database.markDirty();
                return handler.handle(session, request);
            }
        } catch (JsonParseException | IllegalArgumentException e) {
            return Response.error(request, Status.BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            return Response.error(request, Status.SERVER_ERROR, "Internal server error.");
        }
    }
}
