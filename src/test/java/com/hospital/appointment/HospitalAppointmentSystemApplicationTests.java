package com.hospital.appointment;

import com.hospital.appointment.repository.PatientRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:careplus;MODE=MySQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop", "APP_PASSWORD=only-for-unit-tests"
})
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class HospitalAppointmentSystemApplicationTests {
    private static final String API = "/api/patients";
    private static final String PATIENT = """
            {"name":"Sam","email":"Sam@example.org","phone":"0123456789","age":20,"gender":"Other"}
            """;

    @Autowired MockMvc mvc;
    @Autowired PatientRepository patients;

    @BeforeEach
    void clearPatients() {
        patients.deleteAll();
    }

    private long register() throws Exception {
        mvc.perform(post(API + "/register").with(csrf()).contentType(APPLICATION_JSON).content(PATIENT))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("sam@example.org"));
        return patients.findAll().getFirst().getId();
    }

    @Test
    @WithAnonymousUser
    void dashboardAndApiRequireLogin() throws Exception {
        mvc.perform(get("/").accept("text/html")).andExpect(status().is3xxRedirection());
        mvc.perform(get(API)).andExpect(status().isUnauthorized());
        mvc.perform(post(API + "/register").with(csrf()).contentType(APPLICATION_JSON).content(PATIENT))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void requiresCsrfOnWrites() throws Exception {
        mvc.perform(get("/api/csrf")).andExpect(jsonPath("$.token").isNotEmpty());
        mvc.perform(post(API + "/register").contentType(APPLICATION_JSON).content(PATIENT))
                .andExpect(status().isForbidden());
    }

    @Test
    void patientLifecycle() throws Exception {
        String url = API + "/" + register();
        mvc.perform(get(API)).andExpect(jsonPath("$[0].name").value("Sam"));
        mvc.perform(put(url).with(csrf()).contentType(APPLICATION_JSON).content(PATIENT.replace("20", "21")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.age").value(21));
        mvc.perform(patch(url).with(csrf()).contentType(APPLICATION_JSON).content("{\"name\":\" Jo \"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Jo"))
                .andExpect(jsonPath("$.age").value(21));
        mvc.perform(delete(url).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get(url)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsDuplicateEmailsIncludingUpdates() throws Exception {
        register();
        String other = PATIENT.replace("Sam@", "other@");
        mvc.perform(post(API + "/register").with(csrf()).contentType(APPLICATION_JSON)
                        .content(PATIENT.replace("Sam@", "SAM@")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").isNotEmpty());
        mvc.perform(post(API + "/register").with(csrf()).contentType(APPLICATION_JSON).content(other))
                .andExpect(status().isCreated());
        long id = patients.findAll().stream().filter(p -> p.getEmail().startsWith("other@"))
                .findFirst().orElseThrow().getId();
        mvc.perform(patch(API + "/" + id).with(csrf()).contentType(APPLICATION_JSON).content(PATIENT))
                .andExpect(status().isConflict());
        mvc.perform(get(API + "/" + id)).andExpect(jsonPath("$.email").value("other@example.org"));
    }

    @Test
    void cannotReplacePatientThroughRegistration() throws Exception {
        long id = register();
        String body = PATIENT.replace("{", "{\"id\":" + id + ",").replace("Sam@", "new@");
        mvc.perform(post(API + "/register").with(csrf()).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(get(API + "/" + id)).andExpect(jsonPath("$.email").value("sam@example.org"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\":\"  \"}", "{\"age\":null}", "{\"age\":0}", "{\"age\":20.5}",
            "{\"phone\":\"123\"}", "{\"email\":\"broken\"}", "{\"gender\":\"unknown\"}", "{\"typo\":1}"})
    void invalidPatchReturns400AndLeavesRecordUnchanged(String body) throws Exception {
        String url = API + "/" + register();
        mvc.perform(patch(url).with(csrf()).contentType(APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").isNotEmpty());
        mvc.perform(get(url)).andExpect(jsonPath("$.name").value("Sam")).andExpect(jsonPath("$.age").value(20));
    }
}
