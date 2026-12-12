package com.studdybuddy.server.handlers;

import com.studdybuddy.model.StoredFile;
import com.studdybuddy.protocol.Request;
import com.studdybuddy.server.Session;
import com.studdybuddy.server.data.Database;
import com.studdybuddy.server.data.FileStore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

final class FileTransfers {
    private FileTransfers() {}

    static String requireUpload(Session session, Request request) {
        if (session.upload() == null) throw new IllegalArgumentException("No file attached.");
        return StoredFile.validName(request.field("fileName").getAsString());
    }

    static StoredFile store(Database db, Session session, String fileName, FileStore.Owner owner, long id, List<StoredFile> existing) throws IOException {
        if (db.fileStore == null) throw new IllegalStateException("File storage unavailable.");
        final Path upload = session.upload();
        final long size = Files.size(upload);
        final List<String> taken = new ArrayList<>();
        for (StoredFile file : existing) taken.add(file.name());
        final String name = db.fileStore.store(upload, owner, id, fileName, taken);
        return new StoredFile(name, size, Instant.now());
    }

    static void offerDownload(Database db, Session session, FileStore.Owner owner, long id, StoredFile file) {
        session.setDownload(db.fileStore.path(owner, id, file.name()));
    }
}
