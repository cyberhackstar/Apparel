package com.ladiesapparel.returns;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReturnRequestRepository extends JpaRepository<ReturnRequest, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReturnRequest r where r.id = :id")
    java.util.Optional<ReturnRequest> findByIdForUpdate(@Param("id") Long id);
    Page<ReturnRequest> findByUserIdOrderByRequestedAtDesc(Long userId, Pageable pageable);
    Page<ReturnRequest> findByStatusOrderByRequestedAtAsc(ReturnStatus status, Pageable pageable);
    Page<ReturnRequest> findByStatusInOrderByRequestedAtAsc(List<ReturnStatus> statuses, Pageable pageable);
    List<ReturnRequest> findByOrderIdAndStatusIn(Long orderId, List<ReturnStatus> statuses);
}
