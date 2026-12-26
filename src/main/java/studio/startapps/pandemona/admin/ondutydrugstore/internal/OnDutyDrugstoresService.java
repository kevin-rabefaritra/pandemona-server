package studio.startapps.pandemona.admin.ondutydrugstore.internal;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import studio.startapps.pandemona.admin.drugstore.DrugstorePreview;
import studio.startapps.pandemona.admin.drugstore.DrugstoreService;
import studio.startapps.pandemona.admin.drugstore.internal.Drugstore;
import studio.startapps.pandemona.admin.drugstore.internal.DrugstoreRepository;
import studio.startapps.pandemona.admin.ondutydrugstore.exception.OnDutyDrugstoresNotFoundException;
import studio.startapps.pandemona.admin.ondutydrugstore.request.OnDutyDrugstoresRequest;
import studio.startapps.pandemona.util.DataPage;
import studio.startapps.pandemona.util.DateUtils;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service @RequiredArgsConstructor
public class OnDutyDrugstoresService {

    private static final int SUGGESTIONS_WINDOW_DAYS = 180;
    private static final int SUGGESTIONS_LIMIT = 10;

    private final DrugstoreRepository drugstoreRepository;
    private final DrugstoreService drugstoreService;
    private final OnDutyDrugstoresRepository onDutyDrugstoresRepository;

    public DataPage<OnDutyDrugstoresPreview> findAll(Map<String, String> params, Pageable pageable) {
        Specification<OnDutyDrugstores> specification = OnDutyDrugstoresSpecs.withParams(params);
        Page<OnDutyDrugstoresPreview> onDutyDrugstoresPreviews = this.onDutyDrugstoresRepository.findAll(specification, pageable).map(OnDutyDrugstoresPreview::new);
        return new DataPage<>(onDutyDrugstoresPreviews);
    }

    public void save(OnDutyDrugstoresRequest request) {
        Set<Drugstore> drugstores = this.drugstoreRepository.findByIdIn(request.drugstores());

        OnDutyDrugstores onDutyDrugstores = OnDutyDrugstores.builder()
                .startDate(request.startDate())
                .endDate(request.endDate())
                .drugstores(drugstores)
                .build();

        this.onDutyDrugstoresRepository.save(onDutyDrugstores);
    }

    public void update(long id, OnDutyDrugstoresRequest request) throws OnDutyDrugstoresNotFoundException {
        OnDutyDrugstores onDutyDrugstores = this.onDutyDrugstoresRepository.findById(id)
                .orElseThrow(() -> new OnDutyDrugstoresNotFoundException(id));

        Set<Drugstore> drugstores = this.drugstoreRepository.findByIdIn(request.drugstores());
        onDutyDrugstores.setStartDate(request.startDate());
        onDutyDrugstores.setEndDate(request.endDate());
        onDutyDrugstores.setDrugstores(drugstores);

        this.onDutyDrugstoresRepository.save(onDutyDrugstores);
    }

    public OnDutyDrugstoresDetails findById(long id) throws OnDutyDrugstoresNotFoundException {
        OnDutyDrugstores onDutyDrugstores = this.onDutyDrugstoresRepository.findById(id)
            .orElseThrow(() -> new OnDutyDrugstoresNotFoundException(id));

        return new OnDutyDrugstoresDetails(onDutyDrugstores);
    }

    public void deleteById(long onDutyDrugstoresId) {
        this.onDutyDrugstoresRepository.deleteById(onDutyDrugstoresId);
    }

    public List<LocalDate> getNextPeriod() {
        LocalDate today = DateUtils.today();
        LocalDate startDate = DateUtils.nextSaturdayAfter(today);
        OnDutyDrugstores onDutyDrugstores = this.onDutyDrugstoresRepository.getLastOnDutyDrugstores();

        if (onDutyDrugstores != null && onDutyDrugstores.getStartDate().isAfter(today)) {
            startDate = onDutyDrugstores.getEndDate();
        }

        LocalDate endDate = startDate.plusDays(7);
        return List.of(startDate, endDate);
    }

    public List<DrugstorePreview> getSuggestions(String keyword, List<Long> drugstoreIds) {
        if (StringUtils.isNotBlank(keyword)) {
            return this.drugstoreService.findByKeyword(keyword);
        }

        if (drugstoreIds == null || drugstoreIds.isEmpty()) {
            return List.of();
        }

        Set<Long> pickedIds = new HashSet<>(drugstoreIds);
        LocalDate today = DateUtils.today();

        List<OnDutyDrugstores> periods = this.onDutyDrugstoresRepository.findSuggestionCandidates(
                today, today.minusDays(SUGGESTIONS_WINDOW_DAYS));

        // Score each drugstore by the number of periods containing ALL the picked drugstores
        Map<Long, Drugstore> candidatesById = new HashMap<>();
        Map<Long, Integer> scores = new HashMap<>();

        for (OnDutyDrugstores period : periods) {
            Set<Long> periodDrugstoreIds = period.getDrugstores().stream()
                    .map(Drugstore::getId)
                    .collect(Collectors.toSet());

            if (!periodDrugstoreIds.containsAll(pickedIds)) {
                continue;
            }

            for (Drugstore drugstore : period.getDrugstores()) {
                if (pickedIds.contains(drugstore.getId())) {
                    continue;
                }
                candidatesById.putIfAbsent(drugstore.getId(), drugstore);
                scores.merge(drugstore.getId(), 1, Integer::sum);
            }
        }

        return scores.entrySet().stream()
                .sorted(Map.Entry.<Long, Integer>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(SUGGESTIONS_LIMIT)
                .map(entry -> new DrugstorePreview(candidatesById.get(entry.getKey())))
                .toList();
    }
}
