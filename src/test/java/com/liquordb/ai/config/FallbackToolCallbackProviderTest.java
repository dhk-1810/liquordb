package com.liquordb.ai.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FallbackToolCallbackProviderTest {

    @Mock
    private ToolCallbackProvider delegate;

    @Mock
    private ToolCallback toolCallback;

    @Test
    void returnsDelegateToolsWhenAvailable() {
        when(delegate.getToolCallbacks()).thenReturn(new ToolCallback[]{toolCallback});

        assertThat(new FallbackToolCallbackProvider(delegate).getToolCallbacks()).containsExactly(toolCallback);
    }

    @Test
    void returnsNoToolsWhenDelegateFails() {
        when(delegate.getToolCallbacks()).thenThrow(new RuntimeException("Client failed to initialize"));

        assertThat(new FallbackToolCallbackProvider(delegate).getToolCallbacks()).isEmpty();
    }

    @Test
    void returnsToolsAgainAfterDelegateRecovers() {
        when(delegate.getToolCallbacks())
                .thenThrow(new RuntimeException("Client failed to initialize"))
                .thenReturn(new ToolCallback[]{toolCallback});
        FallbackToolCallbackProvider provider = new FallbackToolCallbackProvider(delegate);

        assertThat(provider.getToolCallbacks()).isEmpty();
        assertThat(provider.getToolCallbacks()).containsExactly(toolCallback);
    }
}
