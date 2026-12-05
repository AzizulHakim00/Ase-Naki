package com.azizul.asenaki.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.azizul.asenaki.location.AreaRepository;
import com.azizul.asenaki.monitoring.MonitoringQueryService;
import com.azizul.asenaki.report.ReportService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.ui.Model;

class HomeControllerTest {

    @Test
    void homepageAddsAutomaticMonitoringAttributesWithoutRemovingExistingOnes() {
        var reportService = mock(ReportService.class);
        var areaRepository = mock(AreaRepository.class);
        var monitoring = mock(MonitoringQueryService.class);
        var model = mock(Model.class);
        var showcase = mock(com.azizul.asenaki.report.HomeShowcaseService.class);
        when(showcase.utilitySummaries()).thenReturn(List.of());
        when(showcase.demoReports()).thenReturn(List.of());

        when(reportService.getAllReports()).thenReturn(List.of());
        when(areaRepository.count()).thenReturn(150L);
        when(monitoring.latestPower()).thenReturn(Optional.empty());
        when(monitoring.latestInternet()).thenReturn(Optional.empty());
        when(monitoring.recentPower()).thenReturn(List.of());

        var controller = new HomeController(
                showcase, reportService, mock(com.azizul.asenaki.intelligence.SourceCheckRepository.class), areaRepository, monitoring);

        var view = controller.home(model);

        assertThat(view).isEqualTo("home");
        verify(model).addAttribute(eq("reports"), eq(List.of()));
        verify(model).addAttribute(eq("areaCount"), eq(150L));
        verify(model).addAttribute(eq("powerStatus"), eq(Optional.empty()));
        verify(model).addAttribute(eq("internetStatus"), eq(Optional.empty()));
        verify(model).addAttribute(eq("powerHistory"), eq(List.of()));
    }
}
