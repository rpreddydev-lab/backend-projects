package com.reportmaster.generator;

import com.reportmaster.domain.ReportFormat;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class ReportGeneratorFactory {

    private static final Logger log = LoggerFactory.getLogger(ReportGeneratorFactory.class);

    private final Map<ReportFormat, ReportGenerator> registry = new EnumMap<>(ReportFormat.class);

    public ReportGeneratorFactory(List<ReportGenerator> generators) {
        for (ReportGenerator g : generators) {
            registry.put(g.supportedFormat(), g);
            log.debug("Registered generator {} for format {}", g.getClass().getSimpleName(), g.supportedFormat());
        }
    }

    @PostConstruct
    void validate() {
        for (ReportFormat format : ReportFormat.values()) {
            if (!registry.containsKey(format)) {
                log.warn("No report generator registered for format: {}", format);
            }
        }
    }

    public ReportGenerator getGenerator(ReportFormat format) {
        ReportGenerator gen = registry.get(format);
        if (gen == null) {
            throw new IllegalArgumentException("No report generator found for format: " + format);
        }
        return gen;
    }

    public boolean supports(ReportFormat format) {
        return registry.containsKey(format);
    }
}
