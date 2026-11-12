package com.fundtrack.repo;

import com.fundtrack.domain.FundingRequest;
import com.fundtrack.domain.RequestEvent;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RequestEventRepository extends JpaRepository<RequestEvent, Long> {
    @EntityGraph(attributePaths = {"actor"})
    List<RequestEvent> findByRequestOrderByCreatedAtAscIdAsc(FundingRequest request);
}
