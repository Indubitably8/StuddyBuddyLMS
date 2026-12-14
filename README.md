# StuddyBuddy LMS — Design Document

## 1. Overview

StuddyBuddy is a client-server learning management system which serves to
lower the cost of communication between education technologies while providing
a more liberated approach to education. StuddyBuddy does this by providing a more
loose approach to organizations (one user can be a part of multiple organizations, and roles are classroom-specific)
with future plans to incorporate other software using LTI. A multi-threaded Java server owns all data
(users, organizations, courses, assignments, submission boxes, submissions, and grades),
and clients only ever talk to it by sending requests over a TCP socket (currently via CLI, GUI in development).
Every message is a single line of JSON: the client sends a `Request`, and the server answers with exactly one `Response` carrying the same `requestId`.

The code is split into layers, with dependencies pointing one way. The **protocol** layer is shared by both programs
and doesn't use anything else in the project. The **client** and **server** both use the protocol, but never each other.
Inside the server, a request passes from the networking code, to routing, to the command logic, to storage, and finally to the data classes.

```mermaid
block-beta
    columns 5
    c["Client: MainClient (command-line UI)"]:2 space sl["Client: ServerLink (handshake, heartbeat)"]:2
    space:5
    p["Protocol (shared): Command, Status, Message, Request, Response, Connection"]:5
    space:5
    ms["MainServer"] space cs["ClientSession"] space d["Dispatcher"]
    space:5
    m["Model"] space db["Database / Repositories"] space h["Handlers"]

    c --> sl
    sl -- "JSON over TCP" --> p
    p --> cs
    ms --> cs
    cs --> d
    d --> h
    h --> db
    h --> d
    d --> cs
    cs --> p
    p --> sl
    sl --> c
    db --> m
```

## 2. Protocol layer (`com.studdybuddy.protocol`)

The protocol layer is the agreement between client and server.
Anything both sides need to understand lives here, and nothing here references sockets being accepted, sessions, or storage.

Every operation a client can ask for is a constant in the **`Command`** enum (50 in total),
grouped into connection (`CONNECT`, `PING`, `DISCONNECT`),
session (`SIGNUP`, `LOGIN`, `LOGOUT`), insert/select/update/delete operations for each kind of data, and file transfer.
A few commands don't fit that pattern: `ACCEPT_ORG_MEMBERSHIP` and `ACCEPT_COURSE_MEMBERSHIP` let an invited user join,
and `DISTRIBUTE_SUBMISSION_BOXES` randomly splits a course's students into groups for an assignment. A submission's text can't be edited, so there is no `UPDATE_SUBMISSION`.
Files have their own upload, download, and delete commands for assignments and for submissions (`UPLOAD_ASSIGNMENT_FILE`, `DOWNLOAD_SUBMISSION_FILE`, ...), and `INSERT_SUBMISSION` can also carry a first file.
A file is identified by its parent's id and its name.
Each constant has a numeric id and display name. The outcome of a request goes in a second enum, **`Status`**, which borrows its codes from HTTP:
`OK`, `BAD_REQUEST`, `UNAUTHORIZED`, `FORBIDDEN`, `NOT_FOUND`, `CONFLICT`, and `SERVER_ERROR`. The list is short on purpose: every response already says which command it's answering, so a handful of outcomes covers everything.

The messages themselves are two records, **`Request`** and **`Response`**. A sealed **`Message`** interface ties them together; it only allows those two types, and makes both provide `requestId()`, `command()`, and `attachmentSize()`. A request carries an auto-generated id, a command, and a `JsonElement` payload whose shape depends on the command.
A response adds a status and an optional human-readable message, which can be an error or a warning on success, in addition to data received from the request.
Static factories (`Response.ok`, `Response.error`, `Response.of`) keep handler code readable and pretty looking, and the records' constructors check their fields and replace a missing payload with an empty one, so handlers never have to deal with `null`.

Messages actually travel through **`Connection<In, Out>`**, which wraps a socket and sends or receives one message per line.
It is generic over the incoming and outgoing types, and its constructor is hidden behind two factories
(`Connection.server`, `Connection.client`), so the compiler won't let the server send a request or the client send a response.
It also implements `Closeable` to make try-with resources work with it.
Files travel in the same stream: both records carry an `attachmentSize`, and when it isn't zero, exactly that many raw bytes follow the message's line.
`send(message, inputStream)` writes them, and `readAttachment(outputStream)` copies them out, so a file goes straight between disk and socket without ever being held in memory.
If the receiver ignores an attachment, the next `receive()` skips past it, so a careless caller can't knock the stream out of sync.
Finally, **`Protocol`** holds shared constants: the single Gson instance per programm, the protocol version, the port, the connection timeout and ping interval, and the 50 MB attachment limit.

```mermaid
classDiagram
    direction TB
    class Message {
<<sealed interface>>
requestId() int
command() Command
attachmentSize() long
}
class Request {
<<record>>
int requestId
Command command
JsonElement data
long attachmentSize
}
class Response {
<<record>>
int requestId
Command command
Status status
String message
JsonElement data
long attachmentSize
ok(Request, JsonElement)$ Response
error(Request, Status, String)$ Response
}
class Connection {
server(Socket)$ Connection
client(Socket)$ Connection
send(Out) void
send(Out, InputStream) void
receive() In
readAttachment(OutputStream) void
}
class Command {
<<enum>>
int id
String name
fromId(int)$ Command
}
class Status {
<<enum>>
int id
String message
    }
Message <|.. Request
Message <|.. Response
Request --> Command
Response --> Command
Response --> Status
Connection ..> Message : sends / receives
```

## 3. Server layer (`com.studdybuddy.server`)

The server's job is to turn requests into responses. Each class has one job, and only the first two ever touch the network.

**`MainServer`** is the root. At startup it creates the `Database` and passes it to `Dispatcher.create`,
a factory that builds every handler and registers each command's method (the tests use the same factory, so they run against the real wiring). It then accepts connections in a loop
and starts a virtual thread per client. Each of those threads runs a **`ClientSession`**: receive a request, dispatch it, send the response, and repeat
until the client disconnects, sends `DISCONNECT`, or times out. If a message can't be decoded (malformed JSON, an unknown command),
the client gets a `BAD_REQUEST` with `requestId` `-1` and the connection stays open. Each client also gets a **`Session`**, which holds per-client state, spedifically the logged-in `User`.
`ClientSession` also moves files, so handlers never touch the socket: when a request carries an attachment, it streams the bytes into a temporary file and hands the handler its path through `session.upload()`
(deleting it afterwards unless the handler moved it into the store), and when a handler wants to send a file back it calls `session.setDownload(path)`, after which `ClientSession` streams that file behind the response.
A client must first send `CONNECT` with the protocol version, then `PING` at least once per connection timeout (60 seconds); until it does, or once its pings lapse, every other command is answered with `UNAUTHORIZED`.

Routing is the biggest change from the original HW10 server, which handled every command inside one large `switch` statement.
That was manageable with nine commands, but not with the 50 it has now. Now each command's logic is a method that fits the **`Handler`** interface, `Response handle(Session, Request)`,
and the **`Dispatcher`** looks up the right one in an `EnumMap`. It answers unregistered commands with `BAD_REQUEST`,
and converts exceptions in one place: invalid input becomes `BAD_REQUEST`, and anything unexpected is logged on the server and returned as a generic `SERVER_ERROR`.
It makes everything look really nice mainly.

The handlers themselves live in `server.handlers`, one class per kind of data: `UserHandler`, `OrgHandler`, `OrgMemberHandler`, `CourseHandler`,
`CourseMemberHandler`, `AssignmentHandler`, `SubmissionBoxHandler`, `SubmissionHandler`, and `GradeHandler`.
Each one is given the whole `Database`, since most commands touch more than one kind of data.
A handler decodes the request payload, checks the session (for example, whether the user is logged in) and the user's role, calls the data layer, and builds the response.
They are registered as method references such as `userHandler::login`.

**Below is a diagram of the layout described with the login function as an example.**
```mermaid
sequenceDiagram
    participant C as MainClient
    participant CS as ClientSession
    participant D as Dispatcher
    participant H as UserHandler
    participant R as UserRepository
    C->>CS: {"command":"LOGIN","data":{username,password}}
    CS->>D: dispatch(session, request)
    D->>H: login(session, request)
    H->>R: logIn(username, password)
    R-->>H: User (or null)
    H->>H: session.login(user)
    H-->>D: Response.ok(request, userId)
    D-->>CS: Response
    CS-->>C: {"status":"OK","data":0}
```

## 4. Data and model layers

**Data (`com.studdybuddy.server.data`)** is where the server keeps everything it knows. `Database` is a single object created by `MainServer` and passed to the handlers that need it.
It holds one repository per kind of data. Each repository implements the generic `Repository<T>` interface (`findById`, `insert`, `update`, `delete`) and adds its own lookups on top.
Every client thread shares the same repositories, so their methods are `synchronized`.
Everything the server persists lives under one `data/` folder: `Database.open(Path.of("data"))` loads `data/data.json` and autosaves it every 10 seconds when something changed.
Besides the data itself, `data.json` stores each repository's next id (`nextIds`), so an id is never handed out twice, even after its owner is deleted and the server restarts.
A **`FileStore`** keeps uploaded files in folders named after their parent:

```
data/files/assignments/<assignmentId>/<name>
data/files/submissions/<submissionId>/<name>
data/files/tmp/                        uploads still arriving
```

Every file name must match `Protocol.FILE_NAME_PATTERN` (letters, digits, spaces and `. _ ( ) -`, no Windows-reserved names), so a client-supplied name can never become a path or break on another operating system.
If a parent already has a file by that name (ignoring case), the new one becomes `essay (1).pdf`, `essay (2).pdf`, and so on.
Uploads land in `data/files/tmp/` first and only move into place once a handler accepts them. Files are never deleted directly: after each save, and once at startup, the store removes any file the saved data no longer lists, plus empty folders,
so cascading deletes clean up files for free, and a file only disappears once the deletion itself is safely on disk.
If a real database is added later, only the repositories need to change, not the handlers.

**Model (`com.studdybuddy.model`)** holds the data classes themselves. `User` holds an id, username, and password. Every model has a `toJson` method separate from the GSON functionality so as not to expose private fields (specifically password),
and so that links to other objects are sent as ids (`orgId`, `courseId`, ...) rather than whole nested objects.
**The remaining models follow the protocol's command groups and their relationships:**

```mermaid
block-beta
    columns 7
    org["Organization"] space space space course["Course"] space assignment["Assignment"]
    space:7
    orgm["OrgMembership"] space user["User"] space coursem["CourseMembership"] space space
    space:7
    space space submission["Submission"] space space space box["SubmissionBox"]
    space:7
    space space grade["Grade"] space space space space

    org --> course
    course --> assignment
    org --> orgm
    course --> coursem
    user --> orgm
    user --> coursem
    assignment --> box
    box --> submission
    user --> box
    submission --> grade
```

Membership classes (`OrgMembership`, `CourseMembership`) link a user to an organization or course and carry that user's role and status there.
Organization roles are `OWNER`, `ADMIN`, `TEACHER`, `TEACHING_ASSISTANT`, `STUDENT`, and `GUEST`; course roles are `OWNER`, `TEACHER`, `TEACHING_ASSISTANT`, `STUDENT`, `OVERSEER`, and `GUEST`.
Each role has a rank, so a check like "teaching assistant or above" is a single comparison. Statuses are `INVITED`, `ACTIVE`, `INACTIVE`, and `BANNED`, and only `ACTIVE` members get their role's permissions.
This lets permissions be checked per course rather than globally. Ownership isn't stored separately: whoever holds the `OWNER` membership owns the organization or course, there is exactly one, and it changes only by transfer.
Organization admins automatically become hidden (`secret`) `OVERSEER`s of every course in their organization.
A submission box lists the users who submit to it (a single student, or a group), and a submission has at most one grade.
Assignments and submissions each hold a list of files, each a `StoredFile` record (name, size, and when it was added). Box members can add and remove submission files at any time, so `createdAt` shows graders what arrived when.
Deleting an organization, course, assignment, box, or submission also deletes everything below it in this diagram.
Deleting a user removes their memberships and their place in submission boxes (and is refused while they own an organization).

Additionally, this schema was created with the plan to implement SQL later, though that might not happen.

## 5. Client layer (`com.studdybuddy`, `com.studdybuddy.client`)

`MainClient` is a deliberately minimal command-line interface as of writing, though there are plans to expand it to a basic GUI.
It talks to the server through **`ServerLink`** (`com.studdybuddy.client`), which wraps a client `Connection`, performs the `CONNECT` handshake,
pings the server every 20 seconds from a background daemon thread, and sends `DISCONNECT` when closed. Both threads go through its synchronized `transfer` method, so a ping's response can never be mistaken for a command's.
Writing `file=./essay.pdf` in a command uploads that file with the request, and any file the server sends back is saved to `downloads/` (adding ` (1)`, ` (2)`, ... instead of overwriting).
The client reads one command per line in the form `COMMAND key=value ...`, for example
`insert_org name="My School"` or `insert_submission_box assignmentId=0 userIds=[1, 2]`.
Numbers, `true`/`false`, and `[...]` lists are sent as JSON values and everything else as text. It builds the matching `Request`,
waits for the `Response`, and prints the data as formatted JSON (or the error). `help` prints two text files from `src/main/resources/help/`: `intro.txt`, which explains how to connect, sign up or log in, and the input syntax,
and `commands.txt`, which lists every command with its fields, grouped by the role needed to use it. `commands` prints just the command names.
All validation and permission checks happen on the server, so a modified client cannot bypass them.

## 6. Design decisions

- **JSON instead of Java serialization.** JSON was chosen because messages are human-readable, easy to debug, independent of the language (thus more compatible with LTI in the future),
  and avoid the security risks of deserializing / casting arbitrary Java objects.
- **Binary frames instead of `ObjectOutputStream` for files.** Sending files as serialized objects would have meant switching the whole connection to Java serialization, which brings back that deserialization risk and can't share a socket with line-based JSON.
  Base64 inside the JSON would have worked without changing `Connection`, but it inflates files by a third and forces each one into memory. A size in the message followed by raw bytes keeps the JSON protocol intact and streams files of any size.
- **Handler map instead of a switch.** With 50 commands, a lookup table keeps each command's logic small, separately testable, grouped by area, and most importantly nice to look at,
  and the checks every command needs (like being logged in) only have to be written once, in the dispatcher.
- **Instances instead of static state.** The `Dispatcher`, `Database`, and handlers are created once and passed in through constructors. That lets tests build their own separate servers, and stops random code from changing shared state.
- **Records for messages.** Records can't be changed after they're created, so requests and responses are safe to pass between threads, and their constructor checks still run when Gson builds them.

## 7. Project tiers

The project is planned in three layers. Each one builds on the one before it without changing its structure.

**Core (complete).** A functioning LMS server with every command it needs.
- A 50-command JSON protocol over TCP, with a `Dispatcher` that routes each command to its handler method and turns bad input into clean error responses.
- The full model (organizations, courses, assignments, submission boxes, submissions, grades, and the two membership types), with one repository per kind of data which enforces proper references and deletes that cascade down the hierarchy.
- Role-based permissions per organization and per course: invitations that must be accepted, exactly one owner with transferable ownership, admins as hidden course overseers, and secret memberships that students can't see, etc.
- Some classroom features beyond basic CRUD: random group assignment with `DISTRIBUTE_SUBMISSION_BOXES`, one grade per submission visible only to its recipients and staff, and list-style selects so a client can navigate from its own memberships down to grades without knowing any ids in advance.
-  Thread-safe by design: each client runs on its own virtual thread and every shared repository and model method is synchronized.
- A minimal command-line client and a JUnit suite that drives the real dispatcher with client-style commands.

**Silver: storage and files (complete).** The server keeps its data and handles real coursework.
- Persistent storage in `data/data.json` behind the existing `Repository` interface, so data and id counters survive restarts without any handler changes.
- Minor additional security: passwords are hashed with Argon2id before they are ever written to disk.
- File support: teachers attach any number of files to assignments, and students add and remove files on their submissions. Files are stored in `data/files/` under their parent's id, their name and size are kept on the model, and uploads and downloads go through the protocol so the existing permission checks apply to them unchanged.
- Cascading deletes extended to the files themselves, and tests that check data survives a save-and-reload round trip and that files upload, download, and clean up.

**Gold: a full GUI client.** A graphical client replaces the CLI for easier use.
- Views built around what each role does: students see their courses, upcoming assignments, their submission box, and their grades; teachers manage rosters and invitations, distribute groups, and work through a grading queue; organization admins manage members, roles, and ownership.
- Uploading and downloading files from Silver through normal file dialogs.
- A client-side model layer kept separate from the views and unit-tested on its own. The GUI talks to the server only through the same `ServerLink` and protocol as the CLI, so no permission or validation logic is duplicated on the client.
- Potentially within a seperate git repository entirely to simmulate being seperate softwares.

**Known limitations.** Traffic isn't encrypted, so passwords are hashed on disk but still cross the network in plain text (as do uploaded files).
File names are limited to a safe character set (no accents or other non-ASCII letters), each upload carries one file, files are capped at 50 MB, and while one is uploading the client can't send anything else, pings included.
The client is strictly request-response: `ServerLink` sends one message and waits for its reply, so the server can't push anything (like a new invitation or grade) to a client.
The role-grouped command list in `help/commands.txt` is written by hand, so it has to be updated whenever a handler's permission checks change.
Each of these sits behind the connection, the client, or a single handler class, so they can be fixed later without restructuring anything.

## 8. AI use disclosure

**File sharing (Silver layer, commit "File Sharing (Silver Tier Complete)", December 2026).**
This stretch-layer work was done with **Claude Code** (Anthropic's coding assistant, running the Claude Opus 5.5 model) in my local repository.

*Decisions I made* (the assistant laid out options; I chose):
- Sending files as raw bytes after a JSON message, rather than `ObjectOutputStream` or base64 inside the JSON.
- Files on both assignments and submissions, with any number of files on each.
- Storing files in folders named after their parent (`data/files/assignments/<id>/`, `data/files/submissions/<id>/`) and identifying a file by its parent plus its name.
- Checking file names with a regular expression, and adding a number (`essay (1).pdf`) instead of overwriting.
- Persisting each repository's next id in `data.json` for every repository, not just the file-owning ones.
- Letting box members add and remove submission files at any time, with a `createdAt` on each file.
- Moving all server data into a `data/` folder, and bumping the protocol version to 2.

*What the assistant did:*
- **Design input:** explained why `ObjectOutputStream` would conflict with the line-based JSON `Connection` and with the README's deserialization concern, and proposed the binary-frame format and the save-then-clean-up approach to deleting files.
- **Code:** wrote the implementation:
  - `attachmentSize` on `Message`, `Request`, and `Response`
  - the byte-stream rewrite of `Connection`
  - upload and download handling in `ClientSession` and `Session`
  - `FileStore`, `StoredFile`, and `FileTransfers`
  - the file lists on `Assignment` and `Submission`
  - the six file commands and their handlers
  - `ServerLink.transfer` and the `file=` option in `MainClient`
  - `Protocol.FILE_NAME_PATTERN`
  - `nextIds` saving and loading in `Database`, and `restoreIds()` in each repository
- **Tests:** wrote `FileTransferTest`, the new `PersistenceTest` and `ProtocolTest` cases, and the `TestServer` upload/download helpers, and ran end-to-end checks with a live server and clients.
- **Docs:** updated the help text (`help/commands.txt`) and the README sections on the protocol, data layer, models, client, design decisions, project tiers, and known limitations.
