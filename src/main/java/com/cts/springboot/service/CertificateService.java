package com.cts.springboot.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.cts.springboot.dto.CertificateGenerateRequestDTO;
import com.cts.springboot.dto.CertificateResponseDTO;
import com.cts.springboot.model.TradeCertificate.Status;
import com.cts.springboot.model.TradeCourse.QualificationLevel;

public interface CertificateService {

    CertificateResponseDTO generate(CertificateGenerateRequestDTO dto, String actorEmail);

    CertificateResponseDTO getById(Long certificateID);

    Page<CertificateResponseDTO> getCertificates(Long traineeID, Long courseID,
                                                 QualificationLevel qualificationLevel, Status status,
                                                 Pageable pageable);

    CertificateResponseDTO revoke(Long certificateID, String revocationReason, String actorEmail);

    byte[] downloadPdf(Long certificateID);
}
