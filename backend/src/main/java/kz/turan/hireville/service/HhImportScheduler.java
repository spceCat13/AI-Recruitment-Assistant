package kz.turan.hireville.service;

import kz.turan.hireville.repository.HhRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class HhImportScheduler {

    private final HhRepository hh;
    private final HhService service;

    @Scheduled(fixedDelayString = "${app.hh.schedule-delay-ms:60000}")
    public void importDaily() {
        for (HhRepository.DueSource source : hh.findDueSources()) {
            try {
                service.importDue(source.getOwnerId(), source.getId());
            } catch (RuntimeException exception) {
                log.warn("Ежедневный импорт источника HH {} завершился ошибкой",
                        source.getId(), exception);
            }
        }
    }
}