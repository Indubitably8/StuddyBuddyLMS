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
    c["Client: MainClient (command-line UI)"]:5
    space:5
    p["Protocol (shared): Command, Status, Message, Request, Response, Connection"]:5
    space:5
    ms["MainServer"] space cs["ClientSession"] space d["Dispatcher"]
    space:5
    m["Model"] space db["Database / Repositories"] space h["Handlers"]

    c -- "JSON over TCP" --> p
    p --> cs
    ms --> cs
    cs --> d
    d --> h
    h --> db
    h --> d
    d --> cs
    cs --> p
    p --> c
    db --> m
```

## 2. Protocol layer (`com.studdybuddy.protocol`)

The protocol layer is the agreement between client and server.
Anything both sides need to understand lives here, and nothing here references sockets being accepted, sessions, or storage.

Every operation a client can ask for is a constant in the **`Command`** enum (42 in total so far, not all implemented),
grouped into connection (`CONNECT`, `PING`, `DISCONNECT`),
session (`SIGNUP`, `LOGIN`, `LOGOUT`), and insert/select/update/delete operations for each kind of data.
Each constant has a numeric id and display name. The outcome of a request goes in a second enum, **`Status`**, which borrows its codes from HTTP:
`OK`, `BAD_REQUEST`, `UNAUTHORIZED`, `FORBIDDEN`, `NOT_FOUND`, `CONFLICT`, and `SERVER_ERROR`. The list is short on purpose: every response already says which command it's answering, so a handful of outcomes covers everything.

The messages themselves are two records, **`Request`** and **`Response`**. A sealed **`Message`** interface ties them together; it only allows those two types, and makes both provide `requestId()` and `command()`. A request carries an auto-generated id, a command, and a `JsonElement` payload whose shape depends on the command.
A response adds a status and an optional human-readable message, which can be an error or a warning on success, in addition to data received from the request.
Static factories (`Response.ok`, `Response.error`, `Response.of`) keep handler code readable and pretty looking, and the records' constructors check their fields and replace a missing payload with an empty one, so handlers never have to deal with `null`.

Messages actually travel through **`Connection<In, Out>`**, which wraps a socket and sends or receives one message per line.
It is generic over the incoming and outgoing types, and its constructor is hidden behind two factories
(`Connection.server`, `Connection.client`), so the compiler won't let the server send a request or the client send a response.
It also implements `Closeable` to make try-with resources work with it. Finally, **`Protocol`** holds shared constants: the single Gson instance per programm, the protocol version, the port, and the connection timeout.

```mermaid
classDiagram
    direction TB
    class Message {
<<sealed interface>>
requestId() int
command() Command
}
class Request {
<<record>>
int requestId
Command command
JsonElement data
}
class Response {
<<record>>
int requestId
Command command
Status status
String message
JsonElement data
ok(Request, JsonElement)$ Response
error(Request, Status, String)$ Response
}
class Connection {
server(Socket)$ Connection
client(Socket)$ Connection
send(Out) void
receive() In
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

**`MainServer`** is the root. At startup it creates the `Database`, the handler objects,
and the `Dispatcher`, and registers each command's handler. It then accepts connections in a loop
and starts a virtual thread per client. Each of those threads runs a **`ClientSession`**: receive a request, dispatch it, send the response, and repeat
until the client disconnects, sends `DISCONNECT`, or times out. If a message can't be decoded (malformed JSON, an unknown command),
the client gets a `BAD_REQUEST` with `requestId` `-1` and the connection stays open. Each client also gets a **`Session`**, which holds per-client state, spedifically the logged-in `User`.

Routing is the biggest change from the original HW10 server, which handled every command inside one large `switch` statement.
That was manageable with nine commands, but not with the 42 now planned. Now each command's logic is a method that fits the **`Handler`** interface, `Response handle(Session, Request)`,
and the **`Dispatcher`** looks up the right one in an `EnumMap`. It answers unregistered commands with `BAD_REQUEST`,
and converts exceptions in one place: invalid input becomes `BAD_REQUEST`, and anything unexpected is logged on the server and returned as a generic `SERVER_ERROR`.
It makes everything look really nice mainly.

The handlers themselves live in `server.handlers`, grouped by area.
`UserHandler` exists so far and implements sign-up, login, logout, and viewing, updating, and deleting accounts.
A handler decodes the request payload, checks the session (for example, whether the user is logged in), calls the data layer, and builds the response.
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
For now everything is stored in memory. If a real database is added later, only the repositories need to change, not the handlers.

**Model (`com.studdybuddy.model`)** holds the data classes themselves. `User` holds an id, username, and password. It has a `toJson` method seperate from the GSON functionality so as not to expose private fields (specifically password),
with future models planned to do the same.
**The remaining models follow the protocol's command groups and their relationships:**

```mermaid
block-beta
    columns 7
    org["Organization"] space space space course["Course"] space assignment["Assignment"]
    space:7
    orgm["OrgMember"] space user["User"] space coursem["CourseMember"] space space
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
    user --> submission
    submission --> grade
```

Membership classes (`OrgMember`, `CourseMember`) link a user to an organization or course and carry that user's role there, such as instructor or student.
This lets permissions be checked per course rather than globally.

Additionally, this schema was created with the plan to implement SQL later, though that might not happen.

## 5. Client layer (`com.studdybuddy`)

`MainClient` is a command-line interface as of writing, though there are plans to expand it to a basic GUI.
It opens a client `Connection`, reads commands from standard input, builds the matching `Request` with a JSON payload,
waits for the `Response`, and prints the result. The bulk of this is modeled off of the original implementation in the CS-18000 HW10 Challenge.
All validation and permission checks happen on the server, so a modified client cannot bypass them.

## 6. Design decisions

- **JSON instead of Java serialization.** JSON was chosen because messages are human-readable, easy to debug, independent of the language (thus more compatible with LTI in the future),
  and avoid the security risks of deserializing / casting arbitrary Java objects.
- **Handler map instead of a switch.** With 42 commands planned, a lookup table keeps each command's logic small, separately testable, grouped by area, and most importantly nice to look at,
  and the checks every command needs (like being logged in) only have to be written once, in the dispatcher.
- **Instances instead of static state.** The `Dispatcher`, `Database`, and handlers are created once and passed in through constructors. That lets tests build their own separate servers, and stops random code from changing shared state.
- **Records for messages.** Records can't be changed after they're created, so requests and responses are safe to pass between threads, and their constructor checks still run when Gson builds them.

**Known limitations.** Data isn't saved between restarts, passwords are stored in plain text, and only the account commands are implemented.
Each of these sits behind the data layer or a single handler class, so they can be fixed later without restructuring anything.
