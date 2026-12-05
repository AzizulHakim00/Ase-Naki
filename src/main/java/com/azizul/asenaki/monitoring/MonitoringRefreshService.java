package com.azizul.asenaki.monitoring;

import com.azizul.asenaki.monitoring.external.CloudflareRadarService;
import com.azizul.asenaki.monitoring.external.IodaService;
import com.azizul.asenaki.monitoring.external.PowerGridService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MonitoringRefreshService {

    private static final int PUBLIC_REFRESH_COOLDOWN_MINUTES = 5;

    private final PowerGridService powerGridService;
    private final CloudflareRadarService cloudflareRadarService;
    private final IodaService iodaService;
    private final PowerSnapshotRepository powerSnapshotRepository;
    private final InternetStatusSnapshotRepository internetStatusSnapshotRepository;
    private final MonitoringAggregationService aggregationService;
    private final com.azizul.asenaki.intelligence.SourceCheckRepository checks;

    @Transactional
    public synchronized void refreshAll() {
        performRefresh();
    }

    @Transactional
    public synchronized void refreshIfDue() {
        LocalDateTime cutoff = LocalDateTime.now()
                .minusMinutes(PUBLIC_REFRESH_COOLDOWN_MINUTES);

        boolean recentlyRefreshed = internetStatusSnapshotRepository
                .findTopByOrderByCheckedAtDesc()
                .map(InternetStatusSnapshot::getCheckedAt)
                .filter(checkedAt -> checkedAt != null)
                .map(checkedAt -> checkedAt.isAfter(cutoff))
                .orElse(false);

        if (recentlyRefreshed) {
            return;
        }

        performRefresh();
    }

    private void performRefresh() {
        var power = powerGridService.fetchLatest();
        var check = new com.azizul.asenaki.intelligence.SourceCheck();
        check.setSource("Electricity monitoring");
        check.setCheckedAt(LocalDateTime.now());
        check.setOutcome(power.isPresent() ? "Source reached; latest published reading retrieved." : "Source unavailable or unreadable; showing the last successful reading.");
        checks.save(check);
        power.ifPresent(value -> {
            var previous = powerSnapshotRepository.findTopByOrderByFetchedAtDesc();
            if (previous.isPresent() && previous.get().getObservedAt().equals(value.getObservedAt())
                && previous.get().getDemandMw() == value.getDemandMw()
                && previous.get().getSupplyMw() == value.getSupplyMw()
                && previous.get().getLoadSheddingMw() == value.getLoadSheddingMw()) {
                previous.get().setFetchedAt(value.getFetchedAt());
                powerSnapshotRepository.save(previous.get());
            } else if (previous.isEmpty() || !value.getObservedAt().isBefore(previous.get().getObservedAt())) {
                powerSnapshotRepository.save(value);
            }
        });

        ProviderSignal cloudflare = cloudflareRadarService.checkBangladesh();
        ProviderSignal ioda = iodaService.checkBangladesh();
        MonitoringState overall = aggregationService.aggregate(cloudflare, ioda);

        InternetStatusSnapshot snapshot = new InternetStatusSnapshot();
        snapshot.setCheckedAt(LocalDateTime.now());
        snapshot.setCloudflareState(cloudflare.state());
        snapshot.setIodaState(ioda.state());
        snapshot.setOverallState(overall);
        snapshot.setSummary(aggregationService.summarize(cloudflare, ioda, overall));
        snapshot.setAffectedNetwork(firstNonBlank(
                cloudflare.affectedNetwork(), ioda.affectedNetwork()));
        internetStatusSnapshotRepository.save(snapshot);
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        return second != null && !second.isBlank() ? second : null;
    }
}
