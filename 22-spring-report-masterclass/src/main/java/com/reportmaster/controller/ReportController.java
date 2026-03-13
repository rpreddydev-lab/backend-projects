package com.reportmaster.controller;

import com.reportmaster.domain.ReportStatus;
import com.reportmaster.dto.ReportJobDto;
import com.reportmaster.dto.ReportRequest;
import com.reportmaster.dto.ReportStatsDto;
import com.reportmaster.generator.ReportGeneratorFactory;
import com.reportmaster.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService service;
    private final ReportGeneratorFactory factory;

    public ReportController(ReportService service, ReportGeneratorFactory factory) {
        this.service = service;
        this.factory = factory;
    }

    /**
     * POST /api/reports
     * Body: ReportRequest JSON.
     * If async=false (default), returns 201 with completed job; file available immediately.
     * If async=true, returns 202 Accepted with QUEUED job. Poll GET /{id} for status.
     */
    @PostMapping
    public ResponseEntity<ReportJobDto> generate(@Valid @RequestBody ReportRequest request) {
        ReportJobDto job = service.generate(request);
        HttpStatus status = job.status() == ReportStatus.QUEUED || job.status() == ReportStatus.RUNNING
                ? HttpStatus.ACCEPTED
                : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(job);
    }

    /**
     * GET /api/reports/{id}
     * Returns job status/metadata.
     */
    @GetMapping("/{id}")
    public ReportJobDto getJob(@PathVariable String id) {
        return service.getJob(id);
    }

    /**
     * GET /api/reports
     * Paginated list of all report jobs.
     */
    @GetMapping
    public Page<ReportJobDto> listJobs(@PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return service.listJobs(pageable);
    }

    /**
     * GET /api/reports?status=COMPLETED
     */
    @GetMapping(params = "status")
    public Page<ReportJobDto> listByStatus(@RequestParam ReportStatus status,
                                           @PageableDefault(size = 20) Pageable pageable) {
        return service.listByStatus(status, pageable);
    }

    /**
     * GET /api/reports/{id}/download
     * Streams the generated file with correct Content-Type and Content-Disposition.
     */
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable String id) {
        ReportJobDto dto = service.getJob(id);
        Resource resource = service.download(id);

        String contentType = factory.getGenerator(dto.format()).contentType();
        String extension   = factory.getGenerator(dto.format()).fileExtension();
        String filename    = sanitizeFilename(dto.title()) + "_" + dto.id().substring(0, 8) + "." + extension;

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .body(resource);
    }

    /**
     * POST /api/reports/{id}/cancel
     */
    @PostMapping("/{id}/cancel")
    public ReportJobDto cancel(@PathVariable String id) {
        return service.cancel(id);
    }

    /**
     * GET /api/reports/stats
     * Aggregate statistics about all report jobs.
     */
    @GetMapping("/stats")
    public ReportStatsDto getStats() {
        return service.getStats();
    }

    private String sanitizeFilename(String name) {
        if (name == null) return "report";
        return name.replaceAll("[^a-zA-Z0-9_\\-]", "_").substring(0, Math.min(name.length(), 50));
    }
}
