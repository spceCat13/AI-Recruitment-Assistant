package kz.turan.hireville.service;

import kz.turan.hireville.ai.ResumeAnalysisService;
import kz.turan.hireville.repository.ResumeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;


@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeMetadataService {

    private final ResumeAnalysisService resumeAnalysisService;
    private final ResumeRepository resumeRepository;

    @Async("resumeMetadataExecutor")
    public void extractInBackground(Long ownerId, Long resumeId, String resumeText) {
        try {
            String name = resumeAnalysisService.extractCandidateName(resumeText);

            if (name != null) {
                resumeRepository.fillCandidateNameIfAbsent(resumeId, ownerId, name);
            }
        } catch (RuntimeException exception) {
            log.warn("Извлечение имени для резюме {} не удалось ({})",
                    resumeId, exception.getClass().getSimpleName());
        }
    }
}