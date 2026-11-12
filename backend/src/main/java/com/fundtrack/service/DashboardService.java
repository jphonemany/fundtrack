package com.fundtrack.service;

import com.fundtrack.domain.Program;
import com.fundtrack.domain.RequestStatus;
import com.fundtrack.repo.FundingRequestRepository;
import com.fundtrack.repo.FundingRequestRepository.ProgramStatusTotal;
import com.fundtrack.repo.ProgramRepository;
import com.fundtrack.web.Dtos.DashboardDto;
import com.fundtrack.web.Dtos.ProgramBudgetDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final ProgramRepository programs;
    private final FundingRequestRepository requests;

    public DashboardService(ProgramRepository programs, FundingRequestRepository requests) {
        this.programs = programs;
        this.requests = requests;
    }

    public DashboardDto build() {
        Map<Long, Map<RequestStatus, BigDecimal>> amounts = new HashMap<>();
        Map<RequestStatus, Long> counts = new EnumMap<>(RequestStatus.class);
        for (RequestStatus s : RequestStatus.values()) {
            counts.put(s, 0L);
        }
        for (ProgramStatusTotal t : requests.totalsByProgramAndStatus()) {
            amounts.computeIfAbsent(t.getProgramId(), k -> new EnumMap<>(RequestStatus.class))
                    .put(t.getStatus(), t.getTotal());
            counts.merge(t.getStatus(), t.getCount(), Long::sum);
        }

        List<ProgramBudgetDto> rows = new ArrayList<>();
        BigDecimal totalAllocated = BigDecimal.ZERO;
        BigDecimal totalApproved = BigDecimal.ZERO;
        BigDecimal totalPending = BigDecimal.ZERO;

        for (Program p : programs.findAllByOrderByNameAsc()) {
            Map<RequestStatus, BigDecimal> byStatus = amounts.getOrDefault(p.getId(), Map.of());
            BigDecimal approved = byStatus.getOrDefault(RequestStatus.APPROVED, BigDecimal.ZERO);
            BigDecimal pending = byStatus.getOrDefault(RequestStatus.SUBMITTED, BigDecimal.ZERO);
            BigDecimal allocated = p.getAllocatedAmount();
            double utilization = allocated.signum() == 0 ? 0
                    : approved.multiply(BigDecimal.valueOf(100)).divide(allocated, 1, RoundingMode.HALF_UP).doubleValue();
            rows.add(new ProgramBudgetDto(p.getId(), p.getCode(), p.getName(), p.getFiscalYear(), allocated,
                    approved, pending, allocated.subtract(approved), utilization));
            totalAllocated = totalAllocated.add(allocated);
            totalApproved = totalApproved.add(approved);
            totalPending = totalPending.add(pending);
        }
        return new DashboardDto(totalAllocated, totalApproved, totalPending,
                counts.get(RequestStatus.SUBMITTED), counts, rows);
    }
}
