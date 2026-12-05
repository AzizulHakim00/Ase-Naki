package com.azizul.asenaki.monitoring;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.azizul.asenaki.monitoring.external.CloudflareRadarService;
import com.azizul.asenaki.monitoring.external.IodaService;
import com.azizul.asenaki.monitoring.external.PowerGridService;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MonitoringRefreshServiceTest {

    @Test
    void refreshPersistsSuccessfulPowerAndInternetSnapshots() {
        var powerGrid = mock(PowerGridService.class);
        var cloudflare = mock(CloudflareRadarService.class);
        var ioda = mock(IodaService.class);
        var powerRepository = mock(PowerSnapshotRepository.class);
        var internetRepository = mock(InternetStatusSnapshotRepository.class);
        var aggregation = new MonitoringAggregationService();

        PowerSnapshot power = new PowerSnapshot();
        power.setObservedAt(LocalDateTime.of(2026, 9, 6, 1, 0));
        power.setFetchedAt(LocalDateTime.of(2026, 9, 6, 1, 5));
        power.setDemandMw(15000);
        power.setSupplyMw(14500);
        power.setLoadSheddingMw(500);
        power.setSource("Power Grid Bangladesh PLC");

        when(powerGrid.fetchLatest()).thenReturn(Optional.of(power));
        when(cloudflare.checkBangladesh()).thenReturn(
                new ProviderSignal(MonitoringState.NORMAL, "Cloudflare normal", null));
        when(ioda.checkBangladesh()).thenReturn(
                new ProviderSignal(MonitoringState.NORMAL, "IODA normal", null));

        var service = new MonitoringRefreshService(
                powerGrid, cloudflare, ioda,
                powerRepository, internetRepository, aggregation, mock(com.azizul.asenaki.intelligence.SourceCheckRepository.class));

        service.refreshAll();

        verify(powerRepository).save(power);
        verify(internetRepository).save(any(InternetStatusSnapshot.class));
    }

    @Test
    void powerFailureDoesNotOverwritePreviousPowerSnapshot() {
        var powerGrid = mock(PowerGridService.class);
        var cloudflare = mock(CloudflareRadarService.class);
        var ioda = mock(IodaService.class);
        var powerRepository = mock(PowerSnapshotRepository.class);
        var internetRepository = mock(InternetStatusSnapshotRepository.class);

        when(powerGrid.fetchLatest()).thenReturn(Optional.empty());
        when(cloudflare.checkBangladesh()).thenReturn(
                ProviderSignal.unavailable("Cloudflare unavailable"));
        when(ioda.checkBangladesh()).thenReturn(
                new ProviderSignal(MonitoringState.NORMAL, "IODA normal", null));

        var service = new MonitoringRefreshService(
                powerGrid, cloudflare, ioda,
                powerRepository, internetRepository,
                new MonitoringAggregationService(), mock(com.azizul.asenaki.intelligence.SourceCheckRepository.class));

        service.refreshAll();

        verify(powerRepository, never()).save(any(PowerSnapshot.class));
        verify(internetRepository).save(any(InternetStatusSnapshot.class));
    }

    @Test
    void refreshIfDueSkipsExternalCallsWhenRecentSnapshotExists() {
        var powerGrid = mock(PowerGridService.class);
        var cloudflare = mock(CloudflareRadarService.class);
        var ioda = mock(IodaService.class);
        var powerRepository = mock(PowerSnapshotRepository.class);
        var internetRepository = mock(InternetStatusSnapshotRepository.class);

        InternetStatusSnapshot recent = new InternetStatusSnapshot();
        recent.setCheckedAt(LocalDateTime.now().minusMinutes(1));
        when(internetRepository.findTopByOrderByCheckedAtDesc())
                .thenReturn(Optional.of(recent));

        var service = new MonitoringRefreshService(
                powerGrid, cloudflare, ioda,
                powerRepository, internetRepository,
                new MonitoringAggregationService(), mock(com.azizul.asenaki.intelligence.SourceCheckRepository.class));

        service.refreshIfDue();

        verify(powerGrid, never()).fetchLatest();
        verify(cloudflare, never()).checkBangladesh();
        verify(ioda, never()).checkBangladesh();
    }

    @Test
    void refreshIfDueRefreshesWhenLatestSnapshotIsStale() {
        var powerGrid = mock(PowerGridService.class);
        var cloudflare = mock(CloudflareRadarService.class);
        var ioda = mock(IodaService.class);
        var powerRepository = mock(PowerSnapshotRepository.class);
        var internetRepository = mock(InternetStatusSnapshotRepository.class);

        InternetStatusSnapshot stale = new InternetStatusSnapshot();
        stale.setCheckedAt(LocalDateTime.now().minusMinutes(30));
        when(internetRepository.findTopByOrderByCheckedAtDesc())
                .thenReturn(Optional.of(stale));
        when(powerGrid.fetchLatest()).thenReturn(Optional.empty());
        when(cloudflare.checkBangladesh()).thenReturn(
                ProviderSignal.unavailable("Cloudflare unavailable"));
        when(ioda.checkBangladesh()).thenReturn(
                new ProviderSignal(MonitoringState.NORMAL, "IODA normal", null));

        var service = new MonitoringRefreshService(
                powerGrid, cloudflare, ioda,
                powerRepository, internetRepository,
                new MonitoringAggregationService(), mock(com.azizul.asenaki.intelligence.SourceCheckRepository.class));

        service.refreshIfDue();

        verify(powerGrid).fetchLatest();
        verify(cloudflare).checkBangladesh();
        verify(ioda).checkBangladesh();
        verify(internetRepository).save(any(InternetStatusSnapshot.class));
    }
    @Test
    void olderSourceResponseCannotReplaceNewerSavedReading() {
        var powerGrid = mock(PowerGridService.class);
        var cloudflare = mock(CloudflareRadarService.class);
        var ioda = mock(IodaService.class);
        var powerRepository = mock(PowerSnapshotRepository.class);
        var internetRepository = mock(InternetStatusSnapshotRepository.class);
        PowerSnapshot old = new PowerSnapshot();
        old.setObservedAt(LocalDateTime.now().minusHours(8));
        PowerSnapshot current = new PowerSnapshot();
        current.setObservedAt(LocalDateTime.now().minusMinutes(30));
        when(powerGrid.fetchLatest()).thenReturn(Optional.of(old));
        when(powerRepository.findTopByOrderByFetchedAtDesc()).thenReturn(Optional.of(current));
        when(cloudflare.checkBangladesh()).thenReturn(ProviderSignal.unavailable("Unavailable"));
        when(ioda.checkBangladesh()).thenReturn(ProviderSignal.unavailable("Unavailable"));
        var checks = mock(com.azizul.asenaki.intelligence.SourceCheckRepository.class);
        new MonitoringRefreshService(powerGrid,cloudflare,ioda,powerRepository,internetRepository,
            new MonitoringAggregationService(),checks).refreshAll();
        verify(powerRepository,never()).save(any(PowerSnapshot.class));
        verify(checks).save(any(com.azizul.asenaki.intelligence.SourceCheck.class));
    }

}
