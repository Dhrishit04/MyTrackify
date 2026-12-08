package com.mytrackify.service;

import com.mytrackify.entity.Company;
import com.mytrackify.exception.ResourceNotFoundException;
import com.mytrackify.repository.ApplicationJourneyRepository;
import com.mytrackify.repository.CompanyRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final ApplicationJourneyRepository journeyRepository;

    public CompanyService(CompanyRepository companyRepository, ApplicationJourneyRepository journeyRepository) {
        this.companyRepository = companyRepository;
        this.journeyRepository = journeyRepository;
    }

    /** Recount the company's denormalised totals from the journeys students actually logged. */
    @Transactional
    public void refreshStats(Company company) {
        int apps = (int) journeyRepository.countByProcess_Company_Id(company.getId());
        int offers = (int) journeyRepository.countByProcess_Company_IdAndFinalOutcome(company.getId(), "Selected");
        company.setTotalApplications(apps);
        company.setTotalOffers(offers);
        company.setAvgSuccessRate(apps == 0 ? null
                : BigDecimal.valueOf(offers * 100.0 / apps).setScale(2, RoundingMode.HALF_UP));
        companyRepository.save(company);
    }

    public List<Company> getAllCompanies() {
        return companyRepository.findAll();
    }

    public Page<Company> getCompanies(String sector, Pageable pageable) {
        return companyRepository.findBySectorOptional(sector, pageable);
    }

    public Company getCompanyById(Long id) {
        return companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + id));
    }

    public List<Company> searchCompanies(String query) {
        return companyRepository.findByNameContainingIgnoreCase(query);
    }

    public Company createCompany(Company company) {
        return companyRepository.save(company);
    }
}
