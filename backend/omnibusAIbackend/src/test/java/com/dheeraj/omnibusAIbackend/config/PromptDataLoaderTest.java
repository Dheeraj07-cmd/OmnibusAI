package com.dheeraj.omnibusAIbackend.config;

import com.dheeraj.omnibusAIbackend.entity.Prompt;
import com.dheeraj.omnibusAIbackend.repository.PromptRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PromptDataLoaderTest {

    @Mock
    private PromptRepository promptRepository;

    @InjectMocks
    private PromptDataLoader promptDataLoader;

    @Test
    @SuppressWarnings("unchecked")
    void run_whenNoSystemTemplatesExist_shouldSeedFourSystemTemplates() {
        when(promptRepository.existsByIsSystemTemplateTrue()).thenReturn(false);

        promptDataLoader.run();

        ArgumentCaptor<List<Prompt>> captor = ArgumentCaptor.forClass(List.class);
        verify(promptRepository).saveAll(captor.capture());

        List<Prompt> templates = captor.getValue();
        assertThat(templates).hasSize(4);
        assertThat(templates).allMatch(Prompt::isSystemTemplate);
    }

    @Test
    void run_whenSystemTemplatesAlreadyExist_shouldSkipSeeding() {
        when(promptRepository.existsByIsSystemTemplateTrue()).thenReturn(true);

        promptDataLoader.run();

        verify(promptRepository, never()).saveAll(any());
    }
}