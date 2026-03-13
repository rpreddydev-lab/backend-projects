package com.reportmaster.service;

import com.reportmaster.config.ReportProperties;
import com.reportmaster.domain.*;
import com.reportmaster.dto.ReportJobDto;
import com.reportmaster.dto.ReportRequest;
import com.reportmaster.generator.ReportDataContext;
import com.reportmaster.generator.ReportGenerator;
import com.reportmaster.generator.ReportGeneratorFactory;
import com.reportmaster.repository.ReportJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock private ReportJobRepository jobRepo;
    @Mock private DataFetchService dataFetch;
    @Mock private ReportGeneratorFactory factory;
    @Mock private ReportStorageService storage;
    @Mock private AsyncReportService asyncService;

    private ReportProperties props;
    private ReportService service;

    @BeforeEach
    void setUp() {
        props = new ReportProperties();
        props.setMaxSyncRows(10_000);
        props.setRetentionHours(24);
        service = new ReportService(jobRepo, dataFetch, factory, storage, asyncService, props);
    }

    @Test
    void generate_sync_returnsCompletedJob() {
        // given
        ReportRequest request = new ReportRequest(
                ReportType.EMPLOYEE, ReportFormat.CSV,
                "Employee Report", "user1",
                null, null, null, false, null);

        ReportJob saved = new ReportJob();
        saved.setReportType(ReportType.EMPLOYEE);
        saved.setFormat(ReportFormat.CSV);
        saved.setStatus(ReportStatus.QUEUED);
        saved.setTitle("Employee Report");
        saved.setRequestedBy("user1");

        when(jobRepo.save(any())).thenReturn(saved);
        when(jobRepo.save(argThat(j -> j.getStatus() == ReportStatus.COMPLETED))).thenReturn(saved);

        ReportDataContext ctx = ReportDataContext.builder()
                .title("Employee Report").reportType("EMPLOYEE")
                .headers(java.util.List.of("ID", "Name"))
                .rows(java.util.List.of(java.util.List.of(1L, "Alice")))
                .build();
        when(dataFetch.fetch(any(), any())).thenReturn(ctx);

        ReportGenerator gen = mock(ReportGenerator.class);
        when(gen.generate(any(), any())).thenReturn(new byte[]{1, 2, 3});
        when(gen.fileExtension()).thenReturn("csv");
        when(factory.getGenerator(ReportFormat.CSV)).thenReturn(gen);
        when(storage.store(any(), anyString(), any())).thenReturn("/tmp/report.csv");

        // when
        ReportJobDto result = service.generate(request);

        // then
        assertThat(result).isNotNull();
        verify(jobRepo, atLeast(2)).save(any(ReportJob.class));
        verify(dataFetch).fetch(any(), any());
        verify(gen).generate(any(), any());
        verify(storage).store(any(), eq("csv"), any());
    }

    @Test
    void generate_async_returnsQueuedJob() {
        // given
        ReportRequest request = new ReportRequest(
                ReportType.SALES, ReportFormat.EXCEL,
                "Sales Report", "manager",
                null, null, null, true, null);

        // save() returns the argument with QUEUED status
        when(jobRepo.save(any())).thenAnswer(inv -> {
            ReportJob j = inv.getArgument(0);
            if (j.getStatus() == null) j.setStatus(ReportStatus.QUEUED);
            return j;
        });

        // when
        ReportJobDto result = service.generate(request);

        // then
        assertThat(result.status()).isEqualTo(ReportStatus.QUEUED);
        verify(asyncService).executeAsync(any(), any());
        verify(dataFetch, never()).fetch(any(), any()); // no inline data fetch for async
    }

    @Test
    void getJob_throwsWhenNotFound() {
        when(jobRepo.findById("non-existent")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getJob("non-existent"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void cancel_marksJobCancelled() {
        ReportJob job = new ReportJob();
        job.setStatus(ReportStatus.QUEUED);
        when(jobRepo.findById("job-1")).thenReturn(Optional.of(job));
        when(jobRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReportJobDto result = service.cancel("job-1");
        assertThat(result.status()).isEqualTo(ReportStatus.CANCELLED);
    }

    @Test
    void cancel_failsForCompletedJob() {
        ReportJob job = new ReportJob();
        job.setStatus(ReportStatus.COMPLETED);
        when(jobRepo.findById("job-1")).thenReturn(Optional.of(job));

        assertThatThrownBy(() -> service.cancel("job-1"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void download_throwsWhenNotCompleted() {
        ReportJob job = new ReportJob();
        job.setStatus(ReportStatus.RUNNING);
        when(jobRepo.findById("job-1")).thenReturn(Optional.of(job));

        assertThatThrownBy(() -> service.download("job-1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not ready");
    }
}
