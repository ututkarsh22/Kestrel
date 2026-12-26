# Kestrel Stage 1, explained for a beginner (with NestJS comparisons)

You know a bit of NestJS and are new to Java. This guide walks through **every folder and
every line** of stage 1. Wherever it helps, it compares the Java idea with something you
already know from NestJS / TypeScript.

**Contents**
1. [The big picture](#1-the-big-picture)
2. [Folder structure](#2-folder-structure)
3. [pom.xml, the package.json of Java](#3-pomxml-the-packagejson-of-java)
4. [Java basics you need first](#4-java-basics-you-need-first)
5. [The code, file by file](#5-the-code-file-by-file) (in the order a request flows through it)
6. [The tests](#6-the-tests)
7. [Cheat sheet: NestJS → Java](#7-cheat-sheet-nestjs--java)

---

## 1. The big picture

In NestJS you build an **HTTP server**: the browser sends `GET /users/1`, a controller runs,
and you send back JSON.

Kestrel is also a server, but a lower-level one. It doesn't speak HTTP. It speaks **plain
TCP**: a client opens a raw connection, types a line like `SET name Ankit`, and gets back
`+OK`. That's how databases like Redis, MySQL and PostgreSQL work.

What happens for one command:

```
 Client sends:  SET name Ankit\r\n
      │
      ▼
 KestrelServer     accepts the connection             (like main.ts + app.listen())
      │
      ▼
 ClientHandler     reads lines in a loop              (like the request pipeline)
      │
      ▼
 InlineParser      "SET name Ankit" → [SET, name, Ankit]   (like a body parser)
      │
      ▼
 CommandRegistry   finds SetCommand, checks arg count (like the router + ValidationPipe)
      │
      ▼
 SetCommand        does the work                      (like a controller method)
      │
      ▼
 DataStore         the stored data                    (like a service with a repository)
      │
      ▼
 Reply             turns the result into bytes: +OK\r\n   (like the response serializer)
```

**One big difference from Node.js:** Node runs your code on **one thread** with an event
loop, and you write `async/await` so it isn't blocked while waiting. Java lets you use
**many threads**. Kestrel gives each client its own thread, so the code can just *wait*
(no `await`) and other clients keep running on their own threads.

---

## 2. Folder structure

```
kestrel/
├── pom.xml                         ← like package.json: name, version, dependencies, build settings
├── README.md                       ← project description (for GitHub)
├── .gitignore                      ← files git should ignore (like node_modules/ in Nest)
├── docs/
│   └── stage-1-explained.md        ← this guide
├── target/                         ← BUILD OUTPUT, created by Maven (like dist/). Never edit, never commit.
│   ├── classes/                    ←   compiled .class files (like the .js files in dist/)
│   └── kestrel.jar                 ←   everything zipped into one runnable file
└── src/
    ├── main/java/                  ← the app's source code
    │   └── dev/kestrel/            ← the package folders (explained below)
    │       ├── KestrelServer.java  ← entry point (like main.ts)
    │       ├── network/
    │       │   └── ClientHandler.java
    │       ├── protocol/
    │       │   ├── InlineParser.java
    │       │   ├── ProtocolException.java
    │       │   └── Reply.java
    │       ├── command/
    │       │   ├── Command.java          ← the interface every command follows
    │       │   ├── CommandRegistry.java  ← name → command lookup
    │       │   ├── PingCommand.java
    │       │   ├── EchoCommand.java
    │       │   ├── SetCommand.java
    │       │   ├── GetCommand.java
    │       │   ├── DelCommand.java
    │       │   └── ExistsCommand.java
    │       ├── store/
    │       │   └── DataStore.java
    │       └── cli/
    │           └── KestrelCli.java       ← a separate small program: the client
    └── test/java/                  ← tests (like the *.spec.ts files in Nest)
        └── dev/kestrel/
            ├── KestrelServerTest.java
            ├── command/CommandRegistryTest.java
            └── protocol/
                ├── InlineParserTest.java
                └── ReplyTest.java
```

### Why `src/main/java` and `src/test/java`?
This is the **Maven standard layout**. Every Maven project in the world uses it, so any Java
developer (and IntelliJ / VS Code) knows where things are without any configuration.
- `src/main/java`: code that ships in the app.
- `src/test/java`: tests. They are compiled separately and are **not** included in `kestrel.jar`.

In NestJS, tests sit next to the code (`users.service.ts` + `users.service.spec.ts`). In Java
they live in a mirror folder tree instead: the test for `dev/kestrel/protocol/Reply.java` is
`dev/kestrel/protocol/ReplyTest.java` under `src/test/java`.

### Why `dev/kestrel/...`? (packages)
In Java, **folders are packages**. A file at `src/main/java/dev/kestrel/store/DataStore.java`
must start with:
```java
package dev.kestrel.store;
```
and other files use it with:
```java
import dev.kestrel.store.DataStore;
```
That's the Java version of `import { DataStore } from '../store/data-store'`. The difference
is that Java imports use the **full package name** instead of a relative path, so they never
look like `../../..`.

The `dev.kestrel` prefix is a convention: the package name starts with a domain name written
backwards (`kestrel.dev` → `dev.kestrel`), so your classes can never clash with someone
else's library classes of the same name.

### Why one class per file?
Java's rule: a `public class Foo` must be in a file named exactly `Foo.java`. So in Java you
almost always have one class per file, and the file name tells you the class name.

### How the folders map to NestJS modules
| Kestrel package | What it holds | Closest NestJS idea |
|---|---|---|
| `dev.kestrel` (root) | `KestrelServer`: starts everything | `main.ts` + `AppModule` |
| `network` | handling a TCP connection | the HTTP adapter (Express/Fastify) |
| `protocol` | turning bytes ↔ commands/replies | body parser + response serializer, DTOs |
| `command` | the commands themselves | controllers / route handlers |
| `store` | the data | a service + repository |
| `cli` | a separate client program | a separate app (like a small CLI using `commander`) |

---

## 3. pom.xml, the package.json of Java

**Maven** is Java's build tool, like `npm` + `tsc` together. `pom.xml` ("Project Object
Model") is its configuration file.

| npm | Maven |
|---|---|
| `package.json` | `pom.xml` |
| `npm install` | runs automatically on build: downloads dependencies into `C:\Users\you\.m2\repository` (one shared cache, not a `node_modules` per project) |
| `npm run build` | `mvn compile` (just compile) or `mvn package` (compile + test + make jar) |
| `npm test` | `mvn test` |
| `dist/` | `target/` |

Now `pom.xml` line by line:

```xml
<?xml version="1.0" encoding="UTF-8"?>
```
Every XML file starts with this. It says "this is XML, encoded in UTF-8."

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
```
Standard boilerplate that tells editors which XML schema to validate against (so you get
autocomplete). `modelVersion` is always `4.0.0`. You never change these lines.

```xml
    <groupId>dev.kestrel</groupId>
    <artifactId>kestrel</artifactId>
    <version>0.1.0-SNAPSHOT</version>
```
The project's identity, like `"name"` and `"version"` in package.json.
- `groupId`: who made it (your reversed domain, same as the package prefix).
- `artifactId`: the project's name.
- `version`: `-SNAPSHOT` means "work in progress, not a final release".

```xml
    <name>Kestrel</name>
    <description>A Redis-compatible in-memory database, built from scratch in Java.</description>
```
Human-readable name and description, like `"description"` in package.json.

```xml
    <properties>
        <maven.compiler.release>25</maven.compiler.release>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        <junit.version>5.13.4</junit.version>
    </properties>
```
Settings, a bit like `tsconfig.json`'s `"target"`:
- `maven.compiler.release` `25`: compile for **Java 25**. Lets us use new features like virtual threads and `getFirst()`.
- `sourceEncoding` `UTF-8`: read `.java` files as UTF-8 (so `₹` in a test doesn't break on Windows).
- `junit.version`: a variable we define ourselves and use below as `${junit.version}`.

```xml
    <dependencies>
        <dependency>
            <groupId>org.junit.jupiter</groupId>
            <artifactId>junit-jupiter</artifactId>
            <version>${junit.version}</version>
            <scope>test</scope>
        </dependency>
    </dependencies>
```
Like `"devDependencies"` in package.json. **JUnit 5** is Java's testing framework (like
**Jest**). `<scope>test</scope>` means "only needed for tests, don't ship it": exactly what
devDependencies means. Note the **app itself has zero dependencies**: everything else is
plain Java, which is a nice point for interviews.

```xml
    <build>
        <finalName>kestrel</finalName>
```
Name the output file `kestrel.jar` (instead of the default `kestrel-0.1.0-SNAPSHOT.jar`).

```xml
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <version>3.14.0</version>
            </plugin>
```
Maven does everything through **plugins**. This one compiles `.java` → `.class` (like `tsc`).
We pin the version so builds are the same on every computer.

```xml
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-surefire-plugin</artifactId>
                <version>3.5.3</version>
            </plugin>
```
**Surefire** runs the tests (the plugin behind `mvn test`). It runs every class whose name
ends in `Test`.

```xml
            <plugin>
                <!-- Builds target/kestrel.jar that runs with: java -jar target/kestrel.jar -->
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-jar-plugin</artifactId>
                <version>3.4.2</version>
                <configuration>
                    <archive>
                        <manifest>
                            <mainClass>dev.kestrel.KestrelServer</mainClass>
                        </manifest>
                    </archive>
                </configuration>
            </plugin>
```
Packs the compiled classes into a `.jar` (a zip file). `<mainClass>` writes into the jar
which class has the `main` method, so `java -jar target/kestrel.jar` knows where to start.
Like `"main": "dist/main.js"` in package.json.

### .gitignore
```
target/          ← build output (like dist/)
*.class          ← compiled files
*.log
.idea/  *.iml    ← IntelliJ settings
.vscode/ .classpath .project .settings/   ← VS Code / Eclipse settings
```
Same purpose as in a Nest project: don't commit generated files or personal editor settings.

---

## 4. Java basics you need first

A few Java words appear in every file. Learn these once and the code becomes easy to read.

### Types come *before* the name
```java
String name = "Ankit";        // Java
```
```ts
const name: string = "Ankit"; // TypeScript
```
Java always needs the type, and it's checked by the compiler **and** at runtime (TypeScript
types disappear after compiling; Java types don't).

Common types: `String`, `int` (whole number), `long` (big whole number), `boolean`,
`char` (one character, in single quotes: `'a'`), `byte[]` (raw bytes), `List<String>` (like
`string[]`), `Map<String, Command>` (like `Record<string, Command>` or `Map`).

### Access modifiers
| Java | Meaning | TypeScript |
|---|---|---|
| `public` | usable from anywhere | `public` / `export` |
| `private` | only inside this class | `private` |
| *(nothing)* | only inside the same package (folder) | no exact equivalent |

### `final`
- On a **field**: can be set once (in the constructor), never changed. = TS `readonly`.
- On a **class**: nobody can extend this class (`class X extends MyClass` is forbidden).
  We use it to say "this class isn't designed for inheritance."
- On a **variable**: can't be reassigned. = `const`.

### `static`
Belongs to the **class itself**, not to an object. You call it as `ClassName.method()`
without `new`. Same as `static` in TypeScript.

### `void`
The method returns nothing. Same as TS `void`.

### `null`
Java's "no value". There's no `undefined` in Java: just `null`.

### Interfaces and `implements`
Same idea as TypeScript: an interface is a contract, and a class that `implements` it must
have all its methods. Big difference: TypeScript checks this only while compiling; in Java
the interface really exists at runtime too.

### `@Override`
An **annotation** (Java's decorators, like `@Injectable()` in Nest, but usually simpler).
`@Override` tells the compiler "this method implements/replaces one from the interface or
parent class". If you misspell the method name, the compiler gives an error instead of
silently creating a new method. Like the TS `override` keyword.

### Generics: `List<String>`
Same as TypeScript generics: `List<String>` = a list of strings, like `Array<string>`.

### Exceptions
`throw new SomeException("msg")` and `try { } catch (SomeException e) { }`, just like
TS `throw new Error()` and `try/catch`. Java adds one rule: some exceptions (like
`IOException`) are **checked**: a method that can throw one must say so with
`throws IOException` in its signature, and callers must handle it or pass it on.

### `try-with-resources`
```java
try (Socket socket = ...) {
    // use socket
}   // socket.close() is called automatically here, even if an error happened
```
Like a `try/finally` that always closes things. Anything with a `close()` method
(`AutoCloseable`) can go in the brackets.

---

## 5. The code, file by file

We go in the order a request travels: server → handler → parser → registry → command →
store → reply.

---

### 5.1 `KestrelServer.java`: the entry point (≈ `main.ts`)

In NestJS, `main.ts` does `NestFactory.create(AppModule)` then `app.listen(3000)`. This file
does the same job: build everything, open the port, accept connections.

```java
package dev.kestrel;
```
This file is in the `dev.kestrel` package (the folder `dev/kestrel/`).

```java
import dev.kestrel.command.CommandRegistry;
import dev.kestrel.network.ClientHandler;
import dev.kestrel.store.DataStore;
```
Our own classes from other packages.

```java
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
```
Classes from Java's **standard library** (built in, no install needed; like Node's `net`,
`fs` modules). `java.net` = networking, `java.io` = input/output, `java.util.concurrent` =
threads and thread pools.

```java
/**
 * The Kestrel server: listens on a TCP port and hands each new connection to a
 * {@link ClientHandler} running on its own virtual thread.
 * ...
 */
```
A **Javadoc** comment (`/** ... */`), like JSDoc/TSDoc. `{@link ClientHandler}` becomes a
clickable link in your editor. Hover over the class name in VS Code to see it.

```java
public final class KestrelServer implements AutoCloseable {
```
- `public`: other packages can use it.
- `final`: can't be extended.
- `implements AutoCloseable`: we promise to have a `close()` method. That lets us use the
  server in `try (...)` blocks, and it's a clear signal: "this thing holds resources
  (an open port) and must be closed."

```java
    public static final int DEFAULT_PORT = 6379;
    public static final String VERSION = "0.1.0";
```
**Constants**. `static final` = one value for the whole class, never changes. Like
`export const DEFAULT_PORT = 6379`. Constants are written in `UPPER_SNAKE_CASE`. 6379 is
the port Redis uses, so Redis tools connect to us by default.

```java
    private final ServerSocket serverSocket;
```
A **field** (class property). `ServerSocket` is Java's "listening socket": the thing that
waits for new connections on a port. In Node: `net.createServer()`.

```java
    private final CommandRegistry commands;
```
The command lookup table, passed in from outside (more on why in the constructor).

```java
    // Virtual threads (Java 21+): cheap enough to give every client its own thread.
    private final ExecutorService clientThreads = Executors.newVirtualThreadPerTaskExecutor();
```
An `ExecutorService` runs tasks on threads. This one creates a **new virtual thread for every
task**. Normal (platform) threads are expensive: about 1 MB of memory each, so a few
thousand is the limit. **Virtual threads** (added in Java 21) are tiny: you can have a
million. When a virtual thread waits for the network, Java parks it and uses the real CPU
thread for others. It's the same efficiency as Node's event loop, but you write normal
step-by-step code with no `async/await`.

```java
    private volatile boolean running = true;
```
A flag that says whether the server should keep going. **`volatile`** is a threads thing:
one thread (the one calling `close()`) changes it while another thread (the one in
`serve()`) reads it. Without `volatile`, the reading thread might keep a stale cached copy
and never see the change. Node doesn't need this because it has one thread.

```java
    public KestrelServer(int port, CommandRegistry commands) throws IOException {
```
The **constructor**: in Java it has the same name as the class and no return type (TS uses
the word `constructor`). `throws IOException` warns callers that opening the port can fail
(for example, port already in use).

Passing `commands` in, instead of creating it inside, is **dependency injection**, the same
idea Nest's DI container does for you automatically. We do it by hand. It's what lets the
tests create a server with their own fresh `DataStore`.

```java
        this.commands = commands;
```
Save the parameter into the field. `this.` means "the field", as in TypeScript.

```java
        this.serverSocket = new ServerSocket();
```
Create the listening socket, not attached to a port yet.

```java
        // Lets a restarted server reuse the port at once instead of waiting for the OS.
        serverSocket.setReuseAddress(true);
```
When you stop a server, the operating system may keep the port "busy" for up to a minute.
This option lets us restart immediately.

```java
        serverSocket.bind(new InetSocketAddress(port));
```
Attach to the port and start listening. Like `app.listen(port)`. If `port` is `0`, the OS
picks any free port: the tests use that so they never clash with a running server.

```java
    public int port() {
        return serverSocket.getLocalPort();
    }
```
Returns the real port number (needed when we asked for port 0). Java style uses method
names like `port()` rather than a getter property.

```java
    public void serve() throws IOException {
        while (running) {
```
The **accept loop**. Runs until `close()` sets `running` to false.

```java
            Socket client;
            try {
                client = serverSocket.accept();
```
`accept()` **waits** until a client connects, then returns a `Socket`: a two-way connection
to that one client. Like the `connection` event in Node's `net.createServer(socket => …)`.

```java
            } catch (SocketException e) {
                if (!running) {
                    return; // close() closed the socket to stop us: a normal shutdown
                }
                throw e;
            }
```
When `close()` closes the server socket, the waiting `accept()` fails with a
`SocketException`. If we're shutting down, that's expected, so we just return. Otherwise
it's a real error, so we re-throw it.

```java
            client.setTcpNoDelay(true); // send small replies immediately, don't batch them
```
By default TCP waits a few milliseconds to combine small messages into bigger packets
(Nagle's algorithm). Our replies are tiny (`+OK`) and need to be fast, so we switch that off.
Real Redis does the same.

```java
            clientThreads.submit(new ClientHandler(client, commands));
        }
    }
```
Create a handler for this client and run it on **its own virtual thread**. Then the loop
goes straight back to `accept()` for the next client. So the accept loop never gets stuck
serving one slow client.

```java
    @Override
    public void close() throws IOException {
        running = false;
        serverSocket.close();
        clientThreads.shutdownNow();
    }
```
The `close()` that `AutoCloseable` requires. Order matters:
1. set the flag, so `serve()` knows the next error is a normal stop,
2. close the port, which wakes up `accept()`,
3. `shutdownNow()` interrupts all client threads, which disconnects them.

```java
    public static void main(String[] args) throws IOException {
```
**The starting point of the program.** When you run `java -jar kestrel.jar 6380`, Java calls
this method, and `args` holds the command-line words (`["6380"]`). Like `process.argv` in Node.
It's `static` because no object exists yet when the program starts.

```java
        int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;
```
Use the port from the command line if given, else 6379. `Integer.parseInt` = `parseInt`.
The `? :` operator works exactly like in TS.

```java
        DataStore store = new DataStore();
        KestrelServer server = new KestrelServer(port, CommandRegistry.withDefaults(store));
```
**Wiring everything together**: create the store, create the registry with all commands
using that store, create the server. This is the work Nest's `AppModule` and DI container do
for you; here it's 2 lines.

```java
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                server.close();
            } catch (IOException ignored) {
                // shutting down anyway
            }
            System.out.println("Kestrel stopped.");
        }));
```
A **shutdown hook**: code that runs when the program is stopped with Ctrl+C. Like
`process.on('SIGINT', ...)` in Node, or `app.enableShutdownHooks()` in Nest.
`() -> { ... }` is a Java **lambda**, the same as a TS arrow function `() => { ... }`.

```java
        System.out.printf("Kestrel %s ready on port %d (Ctrl+C to stop)%n", VERSION, server.port());
```
Print to the console. `System.out.println` = `console.log`. `printf` fills in placeholders:
`%s` = a string, `%d` = a whole number, `%n` = a newline.

```java
        server.serve();
    }
}
```
Start the accept loop. This line runs "forever", until Ctrl+C.

---

### 5.2 `network/ClientHandler.java`: one client's conversation

One `ClientHandler` exists per connected client. It loops: read a line → run the command →
send the reply. In Nest terms, it's the whole request pipeline for one connection.

```java
package dev.kestrel.network;

import dev.kestrel.command.CommandRegistry;
import dev.kestrel.protocol.InlineParser;
import dev.kestrel.protocol.ProtocolException;
import dev.kestrel.protocol.Reply;

import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
```
Package and imports, as before.

```java
public final class ClientHandler implements Runnable {
```
`Runnable` is a built-in interface with one method, `run()`. It means "a piece of work a
thread can run". That's why the server could pass it to `clientThreads.submit(...)`.

```java
    private final Socket socket;
    private final CommandRegistry commands;

    public ClientHandler(Socket socket, CommandRegistry commands) {
        this.socket = socket;
        this.commands = commands;
    }
```
Stores the client's connection and the command table. Same constructor pattern as before.

```java
    @Override
    public void run() {
```
This method runs on the client's own virtual thread.

```java
        try (socket;
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = new BufferedOutputStream(socket.getOutputStream())) {
```
A **try-with-resources** with three things to close automatically at the end:
1. `socket`: the connection.
2. `in`: for **reading** from the client. A socket gives raw bytes (`getInputStream()`).
   `InputStreamReader` turns bytes into characters using UTF-8, and `BufferedReader` adds a
   handy `readLine()` method. Java builds streams by wrapping one inside another, like
   piping streams in Node.
3. `out`: for **writing** to the client. `BufferedOutputStream` collects small writes in
   memory and sends them together when we call `flush()`.

```java
            String line;
            while ((line = in.readLine()) != null) {
```
Read one line at a time until the client disconnects. `readLine()` **waits** for the client
to send a line (on a virtual thread, waiting is cheap). It returns `null` when the client
closes the connection, which ends the loop.

```java
                List<String> words;
                try {
                    words = InlineParser.parse(line);
                } catch (ProtocolException e) {
                    send(out, Reply.error("ERR Protocol error: " + e.getMessage()));
                    continue;
                }
```
Split the line into words. If the line is broken (like an unclosed `"`), send an error
reply and `continue` to the next line, so one bad request doesn't kill the connection.
Like a `ValidationPipe` returning 400 Bad Request.

```java
                if (words.isEmpty()) {
                    continue; // blank line: nothing to do
                }
```
Ignore empty lines.

```java
                if (words.getFirst().toUpperCase(Locale.ROOT).equals("QUIT")) {
                    send(out, Reply.OK);
                    return; // try-with-resources closes the socket
                }
```
`QUIT` is special: it ends the connection, so it's handled here instead of in the registry.
- `getFirst()`: the first item of the list (new in Java 21).
- `toUpperCase(Locale.ROOT)`: so `quit`, `Quit` and `QUIT` all work. `Locale.ROOT` avoids a
  famous bug where in Turkish settings `"quit".toUpperCase()` becomes `"QUİT"` (dotted İ).
- `.equals("QUIT")`: **in Java, compare strings with `.equals()`, never `==`**. `==` checks
  if they're the *same object in memory*, not the same text. This is one of the most common
  beginner bugs.

```java
                send(out, commands.execute(words));
            }
```
The main line: run the command and send back its reply.

```java
        } catch (IOException e) {
            // The client went away (closed the window, network dropped). Nothing to clean up
            // beyond what try-with-resources already closes.
        }
    }
```
If the network fails mid-conversation, reading or writing throws `IOException`. That's
normal (clients disconnect all the time), so we just let the thread end. The
try-with-resources has already closed everything.

```java
    private static void send(OutputStream out, Reply reply) throws IOException {
        out.write(reply.encode());
        out.flush();
    }
}
```
A small helper: turn the reply into bytes, write them, and `flush()` so they're actually
sent now instead of waiting in the buffer.

---

### 5.3 `protocol/InlineParser.java`: text → words

Turns `SET greeting "hello world"` into the list `[SET, greeting, hello world]`. Like a body
parser in Nest, but for our command language.

```java
package dev.kestrel.protocol;

import java.util.ArrayList;
import java.util.List;
```
`List` is the interface (the contract), `ArrayList` is the class that implements it (a
growable array, like a JS array).

```java
public final class InlineParser {

    private InlineParser() {
    }
```
A **private constructor**: nobody can do `new InlineParser()`. This class only has a static
method, so creating objects of it makes no sense. It's a "utility class", like a TS file that
only exports functions.

```java
    public static List<String> parse(String line) {
        List<String> words = new ArrayList<>();
```
The result list. `new ArrayList<>()`: the `<>` ("diamond") means "same type as on the left",
so we don't repeat `<String>`.

```java
        StringBuilder current = new StringBuilder();
```
The word being built, character by character. Java `String`s can't be changed (they're
**immutable**), so `s = s + c` in a loop would create a new string every time. A
`StringBuilder` is a changeable text buffer made for exactly this.

```java
        boolean inQuotes = false;
        boolean inWord = false;
```
Two flags that remember where we are: inside `"…"`? in the middle of a word? This style is
called a **state machine**: what a character means depends on the current state.

```java
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
```
A classic for loop over each character. `charAt(i)` = `line[i]` in JS. `char` is a single
character type.

```java
            if (inQuotes) {
                if (c == '\\' && i + 1 < line.length()) {
```
**Inside quotes**, a backslash starts an escape like `\"` or `\n`. In Java code `'\\'` is
how you write *one* backslash character (the first `\` escapes the second). The check
`i + 1 < line.length()` makes sure there is a next character.

```java
                    char next = line.charAt(++i);
```
`++i` moves `i` forward first, then reads that character, so the loop skips it next time.

```java
                    current.append(switch (next) {
                        case 'n' -> '\n';
                        case 'r' -> '\r';
                        case 't' -> '\t';
                        default -> next; // covers \" and \\
                    });
```
A **switch expression** (modern Java): it *returns* a value. `\n` becomes a real newline, etc.;
anything else (like `"` or `\`) is kept as itself. The arrow `->` form never "falls
through" to the next case, unlike the old `switch` with `break`.

```java
                } else if (c == '"') {
                    inQuotes = false;
```
A `"` inside quotes closes the quotes. (We don't save the quote itself.)

```java
                } else {
                    current.append(c);
                }
```
Any other character inside quotes, *including spaces*, is part of the word.

```java
            } else if (c == '"') {
                inQuotes = true;
                inWord = true;
```
**Outside quotes**, a `"` opens quotes. We also mark that a word has started, so `""`
correctly produces an empty word.

```java
            } else if (Character.isWhitespace(c)) {
                if (inWord) {
                    words.add(current.toString());
                    current.setLength(0);
                    inWord = false;
                }
```
A space (or tab) outside quotes **ends the current word**: save it to the list and clear the
builder (`setLength(0)` empties it). Several spaces in a row do nothing extra, because
`inWord` is already false.

```java
            } else {
                current.append(c);
                inWord = true;
            }
        }
```
Any normal character outside quotes is part of a word.

```java
        if (inQuotes) {
            throw new ProtocolException("unbalanced quotes in request");
        }
```
If the line ended while still inside quotes, the request is broken. Throw an error, which
`ClientHandler` catches and turns into an error reply.

```java
        if (inWord) {
            words.add(current.toString());
        }
        return words;
    }
}
```
Save the last word (there's no space after it to trigger saving), then return the list.

---

### 5.4 `protocol/ProtocolException.java`: our own error type

```java
package dev.kestrel.protocol;

/** Thrown when a client sends a request we can't understand. */
public class ProtocolException extends RuntimeException {

    public ProtocolException(String message) {
        super(message);
    }
}
```
A custom error, like `class BadRequestException extends HttpException` in Nest.
- `extends RuntimeException`: it's an **unchecked** exception, so methods don't need to
  declare `throws ProtocolException`.
- `super(message)`: calls the parent's constructor (same as `super()` in TS) so
  `e.getMessage()` returns the text.

A dedicated type lets `ClientHandler` catch *exactly this* error (`catch (ProtocolException e)`)
without accidentally catching unrelated bugs.

---

### 5.5 `command/Command.java`: the contract every command follows

```java
package dev.kestrel.command;

import dev.kestrel.protocol.Reply;

import java.util.List;

public interface Command {

    String name();

    int arity();

    Reply execute(List<String> args);
}
```
(Javadoc comments removed here; read them in the file.)

An **interface**: every command class must have these three methods.
- `name()`: e.g. `"GET"`.
- `arity()`: how many words the command takes, using Redis' rule: a **positive** number N
  means *exactly* N words including the command name (`GET key` → 2); a **negative** number
  -N means *at least* N (`DEL key [key ...]` → -2).
- `execute(args)`: do the work, return a `Reply`. `args` is the words *after* the name.

Methods in an interface are automatically `public` and have no body (`;` instead of `{}`).

**Why this design (the Command pattern)?** Each command is its own small class. To add a
command, you write a class and register it: nothing else changes. Compare with one giant
`switch (name) { case "GET": ... case "SET": ... }` that grows forever. In Nest, it's like
each route handler being its own class instead of one huge controller.

---

### 5.6 `command/CommandRegistry.java`: name → command (≈ the router)

```java
package dev.kestrel.command;

import dev.kestrel.protocol.Reply;
import dev.kestrel.store.DataStore;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CommandRegistry {

    private final Map<String, Command> commands = new HashMap<>();
```
A map from name to command object: `"GET"` → the `GetCommand`. `HashMap` is like a JS `Map`.
The Javadoc explains why a plain `HashMap` is safe here even with many threads: it's filled
once at startup and only read after that. (Writing from many threads at once would need a
thread-safe map.)

```java
    public static CommandRegistry withDefaults(DataStore store) {
        CommandRegistry registry = new CommandRegistry();
        registry.register(new PingCommand());
        registry.register(new EchoCommand());
        registry.register(new SetCommand(store));
        registry.register(new GetCommand(store));
        registry.register(new DelCommand(store));
        registry.register(new ExistsCommand(store));
        return registry;
    }
```
A **static factory method**: builds a registry with every built-in command. The commands that
touch data get the `store` passed in (dependency injection again). This is the Kestrel
equivalent of listing controllers in a Nest `@Module({ controllers: [...] })`.
**When you add `INCR`, you add one line here.**

```java
    public void register(Command command) {
        commands.put(command.name(), command);
    }
```
Add a command to the map under its name.

```java
    public Reply execute(List<String> words) {
        if (words.isEmpty()) {
            return Reply.error("ERR empty command");
        }
```
Safety check: no words, no command.

```java
        String name = words.getFirst();
        Command command = commands.get(name.toUpperCase(Locale.ROOT));
        if (command == null) {
            return Reply.error("ERR unknown command '" + name + "'");
        }
```
Look up the command by its upper-case name (so `get`, `Get` and `GET` all work).
`map.get()` returns `null` if the name isn't there: that's an unknown command, like a 404.

```java
        int arity = command.arity();
        boolean wrongCount = arity > 0 ? words.size() != arity : words.size() < -arity;
```
The argument-count check, done **once here for all commands** so no command has to repeat it:
- positive arity: the count must be exactly equal,
- negative arity: the count must be at least `-arity` (e.g. `-(-2)` = 2).

```java
        if (wrongCount) {
            return Reply.error("ERR wrong number of arguments for '"
                    + command.name().toLowerCase(Locale.ROOT) + "' command");
        }
```
Same error text as real Redis, so Redis tools display it correctly.

```java
        try {
            return command.execute(words.subList(1, words.size()));
        } catch (RuntimeException e) {
            // A bug in one command must never crash the client's connection or the server.
            return Reply.error("ERR " + e.getMessage());
        }
    }
}
```
Run the command with the words after the name. `subList(1, size)` = `words.slice(1)` in JS.
The `catch` is a safety net, like Nest's global exception filter: any unexpected error
becomes an error reply instead of killing the connection.

---

### 5.7 The command classes

All six follow the same shape. Here is `GetCommand` fully; the others only differ in their
three methods.

#### `GetCommand.java`
```java
package dev.kestrel.command;

import dev.kestrel.protocol.Reply;
import dev.kestrel.store.DataStore;

import java.util.List;

/** {@code GET key}: returns the value, or null if the key doesn't exist. */
public final class GetCommand implements Command {
```
`implements Command`: this class follows the contract from 5.5.

```java
    private final DataStore store;

    public GetCommand(DataStore store) {
        this.store = store;
    }
```
It needs the data store, so it receives it in the constructor. In Nest you'd write
`constructor(private readonly store: DataStore) {}` and the DI container would pass it in;
Java needs the field and the assignment written out.

```java
    @Override
    public String name() {
        return "GET";
    }

    @Override
    public int arity() {
        return 2;
    }
```
Name and argument count: `GET key` is exactly 2 words.

```java
    @Override
    public Reply execute(List<String> args) {
        return Reply.bulk(store.get(args.getFirst()));
    }
}
```
Get the value of the first argument (the key). `Reply.bulk(...)` turns it into a reply; if
the value is `null` (no such key), `bulk` returns the "nil" reply automatically.

#### `SetCommand.java`
```java
    public String name()  { return "SET"; }
    public int arity()    { return 3; }          // SET key value
    public Reply execute(List<String> args) {
        store.set(args.get(0), args.get(1));      // key = args[0], value = args[1]
        return Reply.OK;                          // +OK
    }
```
`args.get(0)` is Java's `args[0]` (Java lists don't support the `[ ]` syntax).

#### `DelCommand.java`
```java
    public String name()  { return "DEL"; }
    public int arity()    { return -2; }         // DEL key [key ...]: at least 2 words
    public Reply execute(List<String> args) {
        long deleted = args.stream().filter(store::delete).count();
        return Reply.integer(deleted);
    }
```
`args.stream().filter(...).count()` is like `args.filter(...).length` in JS:
- `stream()` starts a chain of operations over the list,
- `filter(store::delete)` calls `store.delete(key)` for each key and keeps the ones that
  returned `true` (they existed and were deleted),
- `count()` counts them.

`store::delete` is a **method reference**: short for the lambda `key -> store.delete(key)`.

#### `ExistsCommand.java`
```java
    public String name()  { return "EXISTS"; }
    public int arity()    { return -2; }
    public Reply execute(List<String> args) {
        long count = args.stream().filter(store::exists).count();
        return Reply.integer(count);
    }
```
Same pattern as `DEL`, but only checks. If you ask about the same key twice, it's counted
twice: that matches real Redis.

#### `PingCommand.java`
```java
    public String name()  { return "PING"; }
    public int arity()    { return -1; }         // PING [message]: at least 1 word
    public Reply execute(List<String> args) {
        return switch (args.size()) {
            case 0 -> Reply.PONG;                       // PING        → PONG
            case 1 -> Reply.bulk(args.getFirst());      // PING hello  → "hello"
            default -> Reply.error("ERR wrong number of arguments for 'ping' command");
        };
    }
```
PING has no store (it doesn't touch data), so it has no constructor. The arity system can't
say "1 or 2 words", so the command checks the "too many" case itself with a switch
expression.

#### `EchoCommand.java`
```java
    public String name()  { return "ECHO"; }
    public int arity()    { return 2; }          // ECHO message
    public Reply execute(List<String> args) {
        return Reply.bulk(args.getFirst());       // send the message back
    }
```

---

### 5.8 `store/DataStore.java`: where the data lives (≈ a service + repository)

```java
package dev.kestrel.store;

import java.util.concurrent.ConcurrentHashMap;

public final class DataStore {

    private final ConcurrentHashMap<String, String> data = new ConcurrentHashMap<>();
```
**The entire database** in stage 1: a map from key to value, kept in memory.

Why `ConcurrentHashMap` and not `HashMap`? Many client threads read and write **at the
same time**. A normal `HashMap` used that way can lose data or even get corrupted.
`ConcurrentHashMap` is built for this: it's thread-safe, and it locks only the small part of
the map being changed, so threads working on different keys don't wait for each other.

In Node you never think about this because only one piece of your JS runs at a time. In Java,
with real parallel threads, choosing thread-safe structures is part of the job, and it's a
very common interview topic.

```java
    public String get(String key) {
        return data.get(key);
    }
```
Return the value, or `null` if the key doesn't exist.

```java
    public void set(String key, String value) {
        data.put(key, value);
    }
```
Store or replace a value.

```java
    public boolean delete(String key) {
        return data.remove(key) != null;
    }
```
`remove` returns the old value, or `null` if there wasn't one. So `!= null` means "it
existed and is now deleted". That's how `DEL` knows what to count.

```java
    public boolean exists(String key) {
        return data.containsKey(key);
    }

    public int size() {
        return data.size();
    }
}
```
Does the key exist? How many keys in total? (`size` will be used by the dashboard later.)

**Why wrap the map in a class instead of using it directly?** Later we'll add expiry times,
other data types and disk persistence. Because all access goes through `DataStore`, we only
change this one class. Same reason Nest code goes through a service instead of hitting the
database from every controller.

---

### 5.9 `protocol/Reply.java`: result → bytes on the wire

Redis clients expect replies in **RESP** format. The first character says the type, and
every line ends with `\r\n`:

| Type | Bytes sent | Meaning | redis-cli shows |
|---|---|---|---|
| Simple string | `+OK\r\n` | short status | `OK` |
| Error | `-ERR boom\r\n` | something went wrong | `(error) ERR boom` |
| Integer | `:42\r\n` | a number | `(integer) 42` |
| Bulk string | `$5\r\nAnkit\r\n` | data, with its length first | `"Ankit"` |
| Null | `$-1\r\n` | no value | `(nil)` |

```java
package dev.kestrel.protocol;

import java.nio.charset.StandardCharsets;

public sealed interface Reply {
```
A **`sealed` interface**: only the types listed *inside this file* may implement it. So the
compiler knows there are exactly five kinds of reply. It's like a TypeScript union type:
`type Reply = SimpleString | ErrorReply | IntegerReply | BulkString | NullBulkString`.

```java
    Reply OK = new SimpleString("OK");
    Reply PONG = new SimpleString("PONG");
    Reply NULL = new NullBulkString();
```
Ready-made replies we use often. Fields in an interface are automatically
`public static final`: constants. We create them once and reuse them, instead of making a
new object for every `+OK`.

```java
    byte[] encode();
```
Every reply type must be able to turn itself into the exact bytes to send.

```java
    record SimpleString(String value) implements Reply {
        @Override
        public byte[] encode() {
            return ascii("+" + value + "\r\n");
        }
    }
```
A **record** is a short way to write a class that just holds data. This one line
`record SimpleString(String value)` automatically gives you:
- a private final field `value`,
- a constructor `new SimpleString("OK")`,
- a getter `value()`,
- `equals()`, `hashCode()` and `toString()`.

So two `SimpleString("OK")` objects count as **equal**. That's what lets the tests write
`assertEquals(Reply.OK, ...)`. It's like a TS class with only `readonly` fields, or a DTO.

`encode()` builds `+OK\r\n`. `\r\n` = "carriage return + line feed", the line ending network
protocols use.

```java
    record ErrorReply(String message) implements Reply {
        @Override
        public byte[] encode() {
            return ascii("-" + message + "\r\n");
        }
    }

    record IntegerReply(long value) implements Reply {
        @Override
        public byte[] encode() {
            return ascii(":" + value + "\r\n");
        }
    }
```
Same idea with `-` for errors and `:` for numbers. `"..." + value` turns the number into
text automatically.

```java
    record BulkString(String value) implements Reply {
        @Override
        public byte[] encode() {
            // The length prefix counts bytes, not characters: "₹" is 1 char but 3 bytes in UTF-8.
            byte[] payload = value.getBytes(StandardCharsets.UTF_8);
```
Bulk strings send the **length first**, so the client knows exactly how many bytes to read.
The length must be in **bytes**, not characters: `"₹100"` is 4 characters but 6 bytes. If we
used `value.length()`, clients would read the wrong amount and get garbage. So we convert to
UTF-8 bytes first and use that length.

```java
            byte[] header = ascii("$" + payload.length + "\r\n");
```
The header, e.g. `$5\r\n`. Note: arrays use `.length` (a field, no brackets); strings and
lists use `.length()` / `.size()` (methods). A classic Java beginner trap.

```java
            byte[] out = new byte[header.length + payload.length + 2];
            System.arraycopy(header, 0, out, 0, header.length);
            System.arraycopy(payload, 0, out, header.length, payload.length);
            out[out.length - 2] = '\r';
            out[out.length - 1] = '\n';
            return out;
        }
    }
```
Build one byte array: `[header][payload][\r\n]`.
- `new byte[n]` makes an empty array of exactly n bytes (Java arrays have a fixed size).
- `System.arraycopy(from, fromIndex, to, toIndex, count)` copies bytes in, like
  `Buffer.copy` in Node.
- The last two bytes are set to `\r` and `\n` by hand.

```java
    record NullBulkString() implements Reply {
        @Override
        public byte[] encode() {
            return ascii("$-1\r\n");
        }
    }
```
"No value", which redis-cli shows as `(nil)`. A record with no fields: every instance is
equal to every other.

```java
    static Reply error(String message) {
        return new ErrorReply(message);
    }

    static Reply integer(long value) {
        return new IntegerReply(value);
    }

    static Reply bulk(String value) {
        return value == null ? NULL : new BulkString(value);
    }
```
Short helper methods, so command code reads nicely: `Reply.error("...")`,
`Reply.integer(2)`, `Reply.bulk(value)`. `bulk` handles `null` for you, which is why
`GetCommand` is a single line.

```java
    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }
}
```
A private helper shared by the records: text → UTF-8 bytes.

---

### 5.10 `cli/KestrelCli.java`: a small client to try things

A **separate program** (it has its own `main`) that connects to the server, sends what you
type, and prints replies the way `redis-cli` does.

```java
public final class KestrelCli {

    public static void main(String[] args) throws IOException {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 6379;
```
Read the optional host and port from the command line.

```java
        try (Socket socket = new Socket(host, port);
```
**Connect** to the server. On the server side, this is what makes `accept()` return.

```java
             BufferedReader server = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = socket.getOutputStream();
             BufferedReader keyboard = new BufferedReader(
                     new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
```
Three streams, all closed automatically: reading the server's replies, writing to the server,
and reading what you type (`System.in` = the keyboard, like `process.stdin`).

```java
            String prompt = host + ":" + port + "> ";
            System.out.print(prompt);
            String line;
            while ((line = keyboard.readLine()) != null) {
```
Show the prompt (`print` = no newline), then read what you type, line by line. `null` means
the input ended (Ctrl+Z then Enter on Windows).

```java
                if (!line.isBlank()) {
                    out.write((line + "\r\n").getBytes(StandardCharsets.UTF_8));
                    out.flush();
```
Send the typed line to the server with the `\r\n` ending.

```java
                    String reply = readReply(server);
                    if (reply == null) {
                        System.out.println("(connection closed)");
                        return;
                    }
                    System.out.println(reply);
```
Read and print the reply. `null` means the server hung up.

```java
                    if (line.trim().equalsIgnoreCase("quit")) {
                        return;
                    }
                }
                System.out.print(prompt);
            }
        }
    }
```
After `QUIT`, stop. Otherwise show the prompt again.

```java
    private static String readReply(BufferedReader in) throws IOException {
        String line = in.readLine();
        if (line == null || line.isEmpty()) {
            return line;
        }
        String body = line.substring(1);
```
Read the first line of the reply. `substring(1)` drops the first character (the type
marker), like `line.slice(1)`.

```java
        return switch (line.charAt(0)) {
            case '+' -> body;
            case '-' -> "(error) " + body;
            case ':' -> "(integer) " + body;
            case '$' -> body.equals("-1") ? "(nil)" : "\"" + in.readLine() + "\"";
            default -> line;
        };
    }
}
```
Format by type, exactly like redis-cli. A bulk string (`$5`) has its data on the **next
line**, so we read one more line. (Limit: a value that itself contains a newline would
display wrongly. Stage 2 fixes that by reading exactly the number of bytes the length says.)

---

## 6. The tests

JUnit 5 = Jest for Java. Test classes end in `Test`, and each test is a method marked `@Test`.

| Jest | JUnit 5 |
|---|---|
| `describe('Reply', ...)` | the test class `class ReplyTest` |
| `it('encodes ok', () => {...})` | a method with `@Test void encodesOk() {...}` |
| `beforeEach(...)` | `@BeforeEach void setUp()` |
| `afterEach(...)` | `@AfterEach void stop()` |
| `expect(a).toEqual(b)` | `assertEquals(b, a)`: careful, **expected value comes first** |
| `expect(() => f()).toThrow(X)` | `assertThrows(X.class, () -> f())` |
| `expect(x).toBeNull()` | `assertNull(x)` |

Test classes and methods don't need `public` (JUnit 5 finds them anyway).

### `ReplyTest`: checks the exact bytes of each reply type
```java
    private static String encoded(Reply reply) {
        return new String(reply.encode(), StandardCharsets.UTF_8);
    }
```
Helper: bytes → string, so we can compare to readable text like `"+OK\r\n"`.

```java
    @Test
    void bulkStringLengthCountsBytesNotCharacters() {
        assertEquals("$6\r\n₹100\r\n", encoded(Reply.bulk("₹100")));
    }
```
The important one: it proves the length is counted in bytes (6), not characters (4).
Test method names describe the behaviour, so a failure tells you what broke.

### `InlineParserTest`: checks the line → words splitting
For example:
```java
    @Test
    void quotesKeepSpacesInsideOneWord() {
        assertEquals(List.of("SET", "greeting", "hello world"),
                InlineParser.parse("SET greeting \"hello world\""));
    }
```
`List.of(...)` makes a fixed list, like the array literal `["SET", "greeting", "hello world"]`.
Inside a Java string, `\"` is a quote character. Other tests cover extra spaces, empty
quotes, escapes, and the unclosed-quote error (`assertThrows`).

### `CommandRegistryTest`: checks every command, without any network
```java
    private CommandRegistry registry;

    @BeforeEach
    void setUp() {
        registry = CommandRegistry.withDefaults(new DataStore());
    }
```
A **fresh, empty store before every test**, so tests can't affect each other.

```java
    private Reply run(String... words) {
        return registry.execute(List.of(words));
    }
```
`String... words` is a **varargs** parameter: you can call `run("SET", "a", "1")` with any
number of strings and Java packs them into an array. Like `...words: string[]` in TS.

```java
    @Test
    void setThenGet() {
        assertEquals(Reply.OK, run("SET", "name", "Ankit"));
        assertEquals(Reply.bulk("Ankit"), run("GET", "name"));
    }
```
Comparing replies works because records have automatic `equals()`. This is a **unit test**:
it tests the logic directly, which makes it very fast, like testing a Nest service without
starting the HTTP server.

### `KestrelServerTest`: end-to-end over real TCP
Like a Nest **e2e test** with `supertest`: start the real server and talk to it.

```java
    @BeforeEach
    void start() throws IOException {
        server = new KestrelServer(0, CommandRegistry.withDefaults(new DataStore()));
        serverThread = Thread.ofPlatform().start(() -> {
            try {
                server.serve();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
    }
```
Port `0` = any free port. `serve()` runs forever, so it gets its own thread; otherwise the
test would be stuck on that line. The lambda can't throw the checked `IOException`, so it's
wrapped in a `RuntimeException`.

```java
    @AfterEach
    void stop() throws Exception {
        server.close();
        serverThread.join(5_000);
    }
```
Stop the server after each test and wait up to 5 seconds for its thread to finish. `5_000`
is just `5000`; Java allows `_` in numbers for readability.

The tests check: basic commands, quoted values, that a bad request doesn't close the
connection, that `QUIT` closes it, that two clients see the same data, and finally the
**concurrency test**:

```java
    @Test
    void manyClientsAtOnce() throws Exception {
        int clients = 200;
        int writesEach = 50;
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> done = new ArrayList<>();
            for (int i = 0; i < clients; i++) {
                int id = i;
                done.add(pool.submit(() -> {
                    try (Client c = new Client(server.port())) {
                        for (int n = 0; n < writesEach; n++) {
                            assertEquals("+OK\r\n", c.send("SET client:" + id + ":" + n + " v" + n));
                        }
                    }
                    return null;
                }));
            }
            for (Future<?> f : done) {
                f.get(); // rethrows any assertion failure from a client thread
            }
        }
```
- 200 clients run **at the same time**, each on its own virtual thread, each doing 50 `SET`s:
  10,000 writes in total.
- `int id = i;` makes a copy, because a lambda may only use variables that never change, and
  `i` changes on every loop.
- `submit` returns a `Future`: a handle to work still running, like a `Promise`.
  `f.get()` waits for it, like `await`. If the client thread failed an assertion, `get()`
  throws, and the test fails. Looping over all of them is like `await Promise.all(done)`.

```java
        try (Client c = new Client(server.port())) {
            assertEquals("$3\r\nv49\r\n", c.send("GET client:199:49"));
            assertEquals(":2\r\n", c.send("EXISTS client:0:0 client:123:7"));
        }
    }
```
Afterwards, spot-check that the data from different clients really is there.

The `Client` class at the bottom is a tiny test helper: connect, send one line, read one full
reply (two lines for a bulk string).

---

## 7. Cheat sheet: NestJS → Java

| NestJS / TypeScript | Java / Kestrel |
|---|---|
| `package.json` | `pom.xml` |
| `npm` + `tsc` | Maven (`mvn package`) |
| `node_modules/` | `~/.m2/repository` (shared cache) |
| `dist/` | `target/` |
| `main.ts`, `app.listen()` | `KestrelServer.main()`, `serverSocket.bind()` |
| `@Module({ controllers: [...] })` | `CommandRegistry.withDefaults()` |
| Controller / route handler | a `Command` class |
| Router | `CommandRegistry` |
| `ValidationPipe` | the arity check in `CommandRegistry.execute` |
| Service + repository | `DataStore` |
| Global exception filter | the `catch (RuntimeException e)` in `CommandRegistry` |
| `BadRequestException` | `ProtocolException` |
| DTO / union type | `record` / `sealed interface` |
| `constructor(private readonly x: X)` | `private final X x;` + constructor |
| Decorator `@Injectable()` | annotation `@Override` (annotations = decorators) |
| `const` / `readonly` | `final` |
| `x => ...` | `x -> ...` |
| `Promise` / `await` | `Future` / `.get()` (and virtual threads make most waiting invisible) |
| `arr.filter(f).length` | `list.stream().filter(f).count()` |
| `arr[0]` | `list.get(0)` or `list.getFirst()` |
| `a === b` (strings) | `a.equals(b)` |
| `console.log` | `System.out.println` |
| `process.argv` | `String[] args` in `main` |
| Jest `describe` / `it` / `expect` | JUnit test class / `@Test` / `assertEquals` |
| e2e test with supertest | `KestrelServerTest` |

---

**Your exercise:** add `INCR key`.
1. Copy `GetCommand.java` to `IncrCommand.java`, name `"INCR"`, arity `2`.
2. In `execute`: read the current value (missing = `"0"`), convert with `Long.parseLong`,
   add 1, store it back with `store.set(key, String.valueOf(newValue))`, return
   `Reply.integer(newValue)`.
3. If the value isn't a number, `Long.parseLong` throws `NumberFormatException`. Catch it
   and return `Reply.error("ERR value is not an integer or out of range")` (Redis' exact text).
4. Register it in `CommandRegistry.withDefaults`, and add a test in `CommandRegistryTest`.

Bonus question to think about: if 200 clients call `INCR views` at the same time, can the
final number be wrong? (Hint: read, add, write is three steps.) We'll fix it properly in a
later stage, and it's a great interview story.
