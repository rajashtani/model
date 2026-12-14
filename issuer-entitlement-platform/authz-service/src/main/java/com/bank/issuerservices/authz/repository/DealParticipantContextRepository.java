package com.bank.issuerservices.authz.repository;

import com.bank.issuerservices.authz.domain.DealParticipantContextEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DealParticipantContextRepository extends JpaRepository<DealParticipantContextEntity, UUID> {

    List<DealParticipantContextEntity> findByDealIdOrderByCreatedAtDesc(String dealId);

    List<DealParticipantContextEntity> findByPrincipalIdAndDealId(
            String principalId,
            String dealId
    );

    List<DealParticipantContextEntity> findByPrincipalIdAndRevokedAtIsNull(String principalId);

    Optional<DealParticipantContextEntity> findByIdAndDealId(UUID id, String dealId);

    @Query("""
            SELECT d FROM DealParticipantContextEntity d
            WHERE (:dealId IS NULL OR d.dealId = :dealId)
              AND (:productCode IS NULL OR d.productCode = :productCode)
              AND (:orgId IS NULL OR d.orgId = :orgId)
            ORDER BY d.createdAt DESC
            """)
    List<DealParticipantContextEntity> search(
            @Param("dealId") String dealId,
            @Param("productCode") String productCode,
            @Param("orgId") String orgId
    );
}
