package com.bank.issuerservices.authz.service;

import com.bank.issuerservices.authz.config.EntitlementProperties;
import com.bank.issuerservices.authz.domain.DealParticipantContextEntity;
import com.bank.issuerservices.authz.domain.IpaProgramMappingEntity;
import com.bank.issuerservices.authz.model.CreateDealParticipantRequest;
import com.bank.issuerservices.authz.model.CreateIpaProgramMappingRequest;
import com.bank.issuerservices.authz.model.DealParticipantDto;
import com.bank.issuerservices.authz.model.IpaProgramMappingDto;
import com.bank.issuerservices.authz.model.OpaInputRequest.FineGrainedContextInput;
import com.bank.issuerservices.authz.model.ResourceContext;
import com.bank.issuerservices.authz.model.UiEntitlementResponse.ProgramScopes;
import com.bank.issuerservices.authz.repository.DealParticipantContextRepository;
import com.bank.issuerservices.authz.repository.IpaProgramMappingRepository;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Looks up and administers the two optional fine-grained context tables (Deal &amp; IPA PIM/EPIM).
 */
@Service
public class ContextLookupService {

    private final EntitlementProperties properties;
    private final DealParticipantContextRepository dealRepository;
    private final IpaProgramMappingRepository ipaRepository;

    public ContextLookupService(
            EntitlementProperties properties,
            DealParticipantContextRepository dealRepository,
            IpaProgramMappingRepository ipaRepository
    ) {
        this.properties = properties;
        this.dealRepository = dealRepository;
        this.ipaRepository = ipaRepository;
    }

    public boolean isContextDbEnabled() {
        return properties.contextDb().enabled();
    }

    @Transactional(readOnly = true)
    public FineGrainedContextInput lookupContext(String userId, String orgId, ResourceContext resource) {
        if (!isContextDbEnabled() || resource == null || resource.scopeType() == null) {
            return new FineGrainedContextInput(false, false, null);
        }

        if ("DEAL".equalsIgnoreCase(resource.scopeType())) {
            List<DealParticipantContextEntity> matches =
                    dealRepository.findByPrincipalIdAndDealId(userId, resource.scopeId());
            if (matches.isEmpty()) {
                return new FineGrainedContextInput(false, false, null);
            }
            DealParticipantContextEntity best = matches.stream()
                    .min(Comparator
                            .comparing((DealParticipantContextEntity e) -> e.getRevokedAt() != null)
                            .thenComparing(e -> e.getExpiresAt() == null ? Instant.MAX : e.getExpiresAt(),
                                    Comparator.reverseOrder()))
                    .orElse(matches.get(0));
            return new FineGrainedContextInput(
                    true,
                    best.getRevokedAt() != null,
                    best.getExpiresAt() == null ? null : best.getExpiresAt().toString()
            );
        }

        if ("PROGRAM".equalsIgnoreCase(resource.scopeType())) {
            String programType = resolveProgramType(resource.productCode());
            List<IpaProgramMappingEntity> matches = ipaRepository.findMatchingMappings(
                    resource.scopeId(),
                    resource.region(),
                    programType,
                    userId,
                    orgId == null ? "" : orgId
            );
            if (matches.isEmpty()) {
                return new FineGrainedContextInput(false, false, null);
            }
            IpaProgramMappingEntity best = matches.stream()
                    .min(Comparator
                            .comparing((IpaProgramMappingEntity e) -> e.getRevokedAt() != null)
                            .thenComparing(e -> e.getValidUntil() == null ? Instant.MAX : e.getValidUntil(),
                                    Comparator.reverseOrder()))
                    .orElse(matches.get(0));
            return new FineGrainedContextInput(
                    true,
                    best.getRevokedAt() != null,
                    best.getValidUntil() == null ? null : best.getValidUntil().toString()
            );
        }

        return new FineGrainedContextInput(false, false, null);
    }

    @Transactional(readOnly = true)
    public Set<String> findActiveDealIds(String principalId) {
        if (!isContextDbEnabled()) {
            return Set.of();
        }
        Instant now = Instant.now();
        return dealRepository.findByPrincipalIdAndRevokedAtIsNull(principalId).stream()
                .filter(e -> e.getExpiresAt() == null || e.getExpiresAt().isAfter(now))
                .map(DealParticipantContextEntity::getDealId)
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public ProgramScopes findActiveProgramIds(String principalId, String orgId) {
        if (!isContextDbEnabled()) {
            return new ProgramScopes(List.of(), List.of());
        }
        Instant now = Instant.now();
        List<IpaProgramMappingEntity> active = ipaRepository
                .findActiveForPrincipalOrOrg(principalId, orgId == null ? "" : orgId).stream()
                .filter(e -> e.getValidUntil() == null || e.getValidUntil().isAfter(now))
                .toList();

        List<String> pim = active.stream()
                .filter(e -> "PIM".equalsIgnoreCase(e.getProgramType()))
                .map(IpaProgramMappingEntity::getProgramId)
                .distinct()
                .toList();
        List<String> epim = active.stream()
                .filter(e -> "EPIM".equalsIgnoreCase(e.getProgramType()))
                .map(IpaProgramMappingEntity::getProgramId)
                .distinct()
                .toList();
        return new ProgramScopes(pim, epim);
    }

    @Transactional(readOnly = true)
    public List<DealParticipantDto> searchDeals(String dealId, String productCode, String orgId) {
        return dealRepository.search(blankToNull(dealId), blankToNull(productCode), blankToNull(orgId))
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DealParticipantDto> listDealParticipants(String dealId) {
        return dealRepository.findByDealIdOrderByCreatedAtDesc(dealId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public DealParticipantDto assignDealParticipant(String dealId, CreateDealParticipantRequest req, String actor) {
        Instant now = Instant.now();
        Instant expiresAt = req.expiresAt() != null
                ? req.expiresAt()
                : ZonedDateTime.now(ZoneOffset.UTC).plusMonths(6).toInstant();

        DealParticipantContextEntity entity = new DealParticipantContextEntity();
        entity.setId(UUID.randomUUID());
        entity.setDealId(dealId);
        entity.setProductCode(req.productCode());
        entity.setRegion(req.region());
        entity.setPrincipalId(req.principalId());
        entity.setOrgId(req.orgId());
        entity.setDealRole(req.dealRole());
        entity.setDealLifecycle(req.dealLifecycle());
        entity.setValidFrom(now);
        entity.setExpiresAt(expiresAt);
        entity.setCreatedBy(actor);
        entity.setCreatedAt(now);

        return toDto(dealRepository.save(entity));
    }

    @Transactional
    public void revokeDealParticipant(String dealId, UUID id) {
        DealParticipantContextEntity entity = dealRepository.findByIdAndDealId(id, dealId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal participant not found"));
        entity.setRevokedAt(Instant.now());
        dealRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public List<IpaProgramMappingDto> listIpaPrograms(String programType, String region) {
        return ipaRepository.search(blankToNull(programType), blankToNull(region)).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public IpaProgramMappingDto createIpaProgram(CreateIpaProgramMappingRequest req, String actor) {
        IpaProgramMappingEntity entity = new IpaProgramMappingEntity();
        entity.setId(UUID.randomUUID());
        entity.setProgramId(req.programId());
        entity.setProgramType(req.programType().toUpperCase());
        entity.setParticipantOrgId(req.participantOrgId());
        entity.setPrincipalId(blankToNull(req.principalId()));
        entity.setRegion(req.region());
        entity.setValidUntil(req.validUntil());
        entity.setCreatedBy(actor);
        entity.setCreatedAt(Instant.now());

        return toDto(ipaRepository.save(entity));
    }

    @Transactional
    public void revokeIpaProgram(UUID id) {
        IpaProgramMappingEntity entity = ipaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "IPA program mapping not found"));
        entity.setRevokedAt(Instant.now());
        ipaRepository.save(entity);
    }

    private DealParticipantDto toDto(DealParticipantContextEntity e) {
        return new DealParticipantDto(
                e.getId(),
                e.getDealId(),
                e.getProductCode(),
                e.getRegion(),
                e.getPrincipalId(),
                e.getOrgId(),
                e.getDealRole(),
                e.getDealLifecycle(),
                e.getValidFrom(),
                e.getExpiresAt(),
                e.getRevokedAt(),
                e.getCreatedBy(),
                e.getCreatedAt()
        );
    }

    private IpaProgramMappingDto toDto(IpaProgramMappingEntity e) {
        return new IpaProgramMappingDto(
                e.getId(),
                e.getProgramId(),
                e.getProgramType(),
                e.getParticipantOrgId(),
                e.getPrincipalId(),
                e.getRegion(),
                e.getValidUntil(),
                e.getRevokedAt(),
                e.getCreatedBy(),
                e.getCreatedAt()
        );
    }

    private static String resolveProgramType(String productCode) {
        if ("IPA_PIM".equalsIgnoreCase(productCode)) {
            return "PIM";
        }
        if ("IPA_EPIM".equalsIgnoreCase(productCode)) {
            return "EPIM";
        }
        return null;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
