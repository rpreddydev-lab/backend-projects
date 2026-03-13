package com.docker.masterclass.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.Map;

/**
 * DockerInfoController – exposes container runtime information.
 *
 * <p>This endpoint is useful for demonstrating Docker concepts:
 * <ul>
 *   <li>Hostname = container ID (Docker sets the hostname to the short container ID)</li>
 *   <li>Active Spring profile = which Docker environment we're running in</li>
 *   <li>Environment variables injected via docker-compose or Kubernetes ConfigMap</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/docker-info")
public class DockerInfoController {

    private static final Logger log = LoggerFactory.getLogger(DockerInfoController.class);

    @Value("${spring.profiles.active:local}")
    private String activeProfile;

    @Value("${app.version:1.0.0}")
    private String appVersion;

    @Value("${app.env:development}")
    private String appEnv;

    /**
     * Returns runtime info that reveals Docker networking and env-var injection.
     * Try calling this in each profile (local, docker, prod) to see differences.
     */
    @GetMapping
    public Map<String, Object> getDockerInfo() {
        String hostname = "unknown";
        String ip = "unknown";
        try {
            InetAddress addr = InetAddress.getLocalHost();
            hostname = addr.getHostName();   // → short container ID in Docker
            ip = addr.getHostAddress();       // → container IP from bridge network
        } catch (UnknownHostException e) {
            log.warn("Could not resolve hostname", e);
        }

        return Map.of(
                "containerHostname", hostname,        // container ID when inside Docker
                "containerIp", ip,                    // Docker bridge network IP
                "activeProfile", activeProfile,        // local | docker | prod
                "appVersion", appVersion,
                "appEnv", appEnv,
                "javaVersion", System.getProperty("java.version"),
                "javaVendor", System.getProperty("java.vendor"),
                "os", System.getProperty("os.name") + " " + System.getProperty("os.arch"),
                "timestamp", Instant.now().toString()
        );
    }
}
