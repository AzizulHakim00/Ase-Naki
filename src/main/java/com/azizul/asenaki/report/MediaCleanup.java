package com.azizul.asenaki.report;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@RequiredArgsConstructor
public class MediaCleanup {
  private final CloudinaryStorage storage;
  private final MediaCleanupRepository queue;

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void remove(String publicId) {
    if (publicId == null) return;
    if (!storage.delete(publicId)) {
      var task = new MediaCleanupTask();
      task.setPublicId(publicId);
      queue.save(task);
    }
  }

  @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 3600000, initialDelay = 300000)
  public void retry() {
    for (var task :
        queue.findAll(org.springframework.data.domain.PageRequest.of(0, 20)).getContent()) {
      if (storage.delete(task.getPublicId())) queue.delete(task);
      else {
        task.setAttempts(task.getAttempts() + 1);
        queue.save(task);
      }
    }
  }
}
