package dev.wakey.testsupport;

import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** A MockMvc that runs the real filter chains and the Spring Session repository filter. */
@AutoConfigureMockMvc
public abstract class SecurityIntegrationTest extends PostgresIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    void setMockMvc(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    protected MockMvc mockMvc() {
        return Objects.requireNonNull(mockMvc);
    }
}
