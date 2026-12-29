package com.ses.whodatidols.controller;

import com.ses.whodatidols.model.Actor;
import com.ses.whodatidols.repository.ActorRepository;
import com.ses.whodatidols.service.TmdbService;
import com.ses.whodatidols.service.TranslationService;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ActorControllerResolveTest {

    @Test
    void resolveActorSupportsTvmazeIdAndTranslatesBio() {
        ActorRepository actorRepo = mock(ActorRepository.class);
        TmdbService tmdb = mock(TmdbService.class);
        TranslationService translation = mock(TranslationService.class);

        UUID actorId = UUID.randomUUID();
        Actor actor = new Actor();
        actor.setId(actorId);
        actor.setName("Actor Two");
        actor.setTvmazeId(42);
        actor.setBiography("Actor Two is a Japanese actor.");

        when(actorRepo.findOrCreateActor("Actor Two", null, null, 42)).thenReturn(actorId);
        when(actorRepo.findById(actorId)).thenReturn(actor);
        when(tmdb.searchPersonId("Actor Two")).thenReturn(null);
        when(translation.isAlreadyTurkish("Actor Two is a Japanese actor.")).thenReturn(false);
        when(translation.translateToTurkish("Actor Two is a Japanese actor."))
                .thenReturn("Actor Two, Japon bir oyuncudur.");
        when(actorRepo.getMoviesForActor(actorId)).thenReturn(Collections.emptyList());
        when(actorRepo.getSeriesForActor(actorId)).thenReturn(Collections.emptyList());

        ActorController controller = new ActorController(actorRepo, tmdb, translation);
        ResponseEntity<Map<String, Object>> resp = controller.resolveActor("Actor Two", null, 42, null);

        assertEquals(200, resp.getStatusCode().value());
        assertNotNull(resp.getBody());
        assertEquals("Actor Two, Japon bir oyuncudur.", resp.getBody().get("biography"));
        verify(actorRepo).updateActorDetails(actorId, "Actor Two, Japon bir oyuncudur.", null, null, null, null, null);
    }

    @Test
    void resolveActorReturnsBadRequestWhenNoIdentifiersProvided() {
        ActorController controller = new ActorController(
                mock(ActorRepository.class),
                mock(TmdbService.class),
                mock(TranslationService.class));
        ResponseEntity<Map<String, Object>> resp = controller.resolveActor("", 0, -1, null);
        assertEquals(400, resp.getStatusCode().value());
    }
}
