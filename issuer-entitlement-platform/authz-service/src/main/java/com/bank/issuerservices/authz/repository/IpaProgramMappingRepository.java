package com.bank.issuerservices.authz.repository;

import com.bank.issuerservices.authz.domain.IpaProgramMappingEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IpaProgramMappingRepository extends JpaRepository<IpaProgramMappingEntity, UUID> {

    @Query("""
            SELECT p FROM IpaProgramMappingEntity p
            WHERE p.programId = :programId
              AND p.region = :region
              AND (:programType IS NULL OR p.programType = :programType)
              AND (p.principalId = :principalId OR (p.principalId IS NULL AND p.participantOrgId = :orgId))
            """)
    List<IpaProgramMappingEntity> findMatchingMappings(
            @Param("programId") String programId,
            @Param("region") String region,
            @Param("programType") String programType,
            @Param("principalId") String principalId,
            @Param("orgId") String orgId
    );

    @Query("""
            SELECT p FROM IpaProgramMappingEntity p
            WHERE p.revokedAt IS NULL
              AND (p.principalId = :principalId OR (p.principalId IS NULL AND p.participantOrgId = :orgId))
            """)
    List<IpaProgramMappingEntity> findActiveForPrincipalOrOrg(
            @Param("principalId") String principalId,
            @Param("orgId") String orgId
    );

    @Query("""
            SELECT p FROM IpaProgramMappingEntity p
            WHERE (:programType IS NULL OR p.programType = :programType)
              AND (:region IS NULL OR p.region = :region)
            ORDER BY p.createdAt DESC
            """)
    List<IpaProgramMappingEntity> search(
            @Param("programType") String programType,
            @Param("region") String region
    );
}
