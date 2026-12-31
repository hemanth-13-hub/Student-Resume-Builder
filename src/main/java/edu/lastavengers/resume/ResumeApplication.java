package edu.lastavengers.resume;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ResumeApplication {
    public static void main(String[] args) throws java.io.IOException {
        if (args.length == 1 && args[0].equals("--reader-service")) {
            ReaderSocket.serve();
            return;
        }
        if (args.length == 1 && args[0].equals("--read-resume")) {
            DocumentReader.run();
            return;
        }
        SpringApplication.run(ResumeApplication.class, args);
    }
}
