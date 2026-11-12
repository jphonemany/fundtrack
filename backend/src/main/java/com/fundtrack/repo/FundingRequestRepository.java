package com.fundtrack.repo;

import com.fundtrack.domain.AppUser;
import com.fundtrack.domain.FundingRequest;
import com.fundtrack.domain.Program;
import com.fundtrack.domain.RequestStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface FundingRequestRepository extends JpaRepository<FundingRequest, Long> {

    @EntityGraph(attributePaths = {"program", "requester"})
    List<FundingRequest> findAllByOrderByUpdatedAtDesc();

    @EntityGraph(attributePaths = {"program", "requester"})
    List<FundingRequest> findByRequesterOrderByUpdatedAtDesc(AppUser requester);

    @Query("select coalesce(sum(r.amount), 0) from FundingRequest r "
            + "where r.program = :program and r.status = :status")
    BigDecimal sumAmount(@Param("program") Program program, @Param("status") RequestStatus status);

    @Query("select r.program.id as programId, r.status as status, sum(r.amount) as total, count(r) as count "
            + "from FundingRequest r group by r.program.id, r.status")
    List<ProgramStatusTotal> totalsByProgramAndStatus();

    interface ProgramStatusTotal {
        Long getProgramId();
        RequestStatus getStatus();
        BigDecimal getTotal();
        Long getCount();
    }
}
