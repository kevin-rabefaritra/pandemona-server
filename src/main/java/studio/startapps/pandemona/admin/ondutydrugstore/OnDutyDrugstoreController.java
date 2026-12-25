package studio.startapps.pandemona.admin.ondutydrugstore;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import studio.startapps.pandemona.admin.drugstore.DrugstorePreview;
import studio.startapps.pandemona.admin.ondutydrugstore.exception.OnDutyDrugstoresNotFoundException;
import studio.startapps.pandemona.admin.ondutydrugstore.internal.OnDutyDrugstoresDetails;
import studio.startapps.pandemona.admin.ondutydrugstore.internal.OnDutyDrugstoresPreview;
import studio.startapps.pandemona.admin.ondutydrugstore.internal.OnDutyDrugstoresService;
import studio.startapps.pandemona.admin.ondutydrugstore.request.OnDutyDrugstoresRequest;
import studio.startapps.pandemona.util.DataPage;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/onduty-drugstores")
public class OnDutyDrugstoreController {

    private static final int PAGE_SIZE = 15;
    private static final String SORT_BY = "endDate";

    private final OnDutyDrugstoresService onDutyDrugstoresService;

    public OnDutyDrugstoreController(OnDutyDrugstoresService onDutyDrugstoresService) {
        this.onDutyDrugstoresService = onDutyDrugstoresService;
    }

    @GetMapping
    public DataPage<OnDutyDrugstoresPreview> findAll(@RequestParam Map<String, String> params, @PageableDefault(size = PAGE_SIZE, sort = SORT_BY, direction = Sort.Direction.DESC) Pageable pageable) {
        return onDutyDrugstoresService.findAll(params, pageable);
    }

    @GetMapping(path = "/{onDutyDrugstoresId}")
    public OnDutyDrugstoresDetails get(@PathVariable long onDutyDrugstoresId) throws OnDutyDrugstoresNotFoundException {
        return onDutyDrugstoresService.findById(onDutyDrugstoresId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void save(@RequestBody OnDutyDrugstoresRequest request) {
        onDutyDrugstoresService.save(request);
    }

    @PutMapping("/{onDutyDrugstoresId}")
    public void update(@PathVariable long onDutyDrugstoresId, @RequestBody OnDutyDrugstoresRequest request) throws OnDutyDrugstoresNotFoundException {
        onDutyDrugstoresService.update(onDutyDrugstoresId, request);
    }

    @DeleteMapping(value = "/{onDutyDrugstoresId}")
    public void delete(@PathVariable long onDutyDrugstoresId) {
        onDutyDrugstoresService.deleteById(onDutyDrugstoresId);
    }

    @GetMapping(path = "/next-period")
    public List<LocalDate> getNextPeriod() {
        return onDutyDrugstoresService.getNextPeriod();
    }

    @GetMapping(path = "/suggestions")
    public List<DrugstorePreview> getSuggestions(
            @RequestParam(name = "q", required = false, defaultValue = "") String keyword,
            @RequestParam(name = "drugstoreIds", required = false) List<Long> drugstoreIds) {
        return onDutyDrugstoresService.getSuggestions(keyword, drugstoreIds);
    }
}
