package com.fileupload.exception;

import com.fileupload.domain.FileStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class FileNotAvailableException extends RuntimeException {
    public FileNotAvailableException(String fileId, FileStatus status) {
        super("File " + fileId + " is not available for download (status: " + status + ")");
    }

    public FileNotAvailableException(String fileId, String status) {
        super("File " + fileId + " is not available for download (status: " + status + ")");
    }
}

