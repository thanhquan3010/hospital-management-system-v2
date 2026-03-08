package com.hms.patientidentity.api;

import java.util.List;

import jakarta.validation.Valid;

import com.hms.patientidentity.api.PatientApiModels.PatientResponse;
import com.hms.patientidentity.api.PatientApiModels.PatientSearchResult;
import com.hms.patientidentity.api.PatientApiModels.RegisterPatientRequest;
import com.hms.patientidentity.application.PatientService;
import com.hms.shared.api.CollectionResponse;
import com.hms.shared.infrastructure.config.CorrelationIdFilter;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/v1/patients")
public class PatientController {
    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    @PostMapping({"", "/register"})
    public PatientResponse registerPatient(
            @Valid @RequestBody RegisterPatientRequest request,
            @RequestHeader(CorrelationIdFilter.HEADER_NAME) String correlationId
    ) {
        return patientService.registerPatient(request, correlationId);
    }

    @GetMapping("/search")
    public CollectionResponse<PatientSearchResult> searchPatients(@RequestParam String query) {
        List<PatientSearchResult> results = patientService.searchPatients(query);
        return new CollectionResponse<>(results, java.time.Instant.now());
    }
}
