package com.mackessels.fittrackbackend.integration;

import com.jayway.jsonpath.JsonPath;
import com.mackessels.fittrackbackend.model.FoodEntry;
import com.mackessels.fittrackbackend.model.Role;
import com.mackessels.fittrackbackend.model.User;
import com.mackessels.fittrackbackend.repository.FoodEntryRepository;
import com.mackessels.fittrackbackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import com.mackessels.fittrackbackend.model.ActivityLevel;
import com.mackessels.fittrackbackend.model.DietPlan;
import com.mackessels.fittrackbackend.model.Gender;
import com.mackessels.fittrackbackend.model.Pace;
import com.mackessels.fittrackbackend.repository.DietRepository;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FoodEntryRepository foodEntryRepository;

    @Autowired
    private DietRepository dietRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void cleanUp() {
        userRepository.deleteAll();
    }

    private User createUser(String name, Role role) {
        return userRepository.save(
                new User(null, name, passwordEncoder.encode("secret"), role)
        );
    }

    private String login(String name) throws Exception {
        String response = mockMvc.perform(post("/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "%s",
                                    "password": "secret"
                                }
                                """.formatted(name)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return JsonPath.read(response, "$.token");
    }

    @Test
    void admin_canListUsersWithoutPasswords() throws Exception {
        createUser("admin", Role.ADMIN);
        String token = login("admin");

        mockMvc.perform(get("/admin/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("admin"))
                .andExpect(jsonPath("$[0].role").value("ADMIN"))
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    @Test
    void trainee_cannotAccessAdminEndpoints() throws Exception {
        User trainee = createUser("trainee", Role.TRAINEE);
        String token = login("trainee");

        mockMvc.perform(get("/admin/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/admin/users/{id}/coach", trainee.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(""" 
                                {"coachId": null}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/admin/users/{id}/role", trainee.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role": "ADMIN"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_canAssignCoachAndSaveAssignment() throws Exception {
        createUser("admin", Role.ADMIN);
        User trainee = createUser("trainee", Role.TRAINEE);
        User coach = createUser("coach", Role.COACH);
        String token = login("admin");

        mockMvc.perform(put("/admin/users/{id}/coach", trainee.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"coachId": %d}
                                """.formatted(coach.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coachId").value(coach.getId()));

        User savedTrainee = userRepository.findById(trainee.getId()).orElseThrow();
        assertNotNull(savedTrainee.getCoach());
        assertEquals(coach.getId(), savedTrainee.getCoach().getId());
    }

    @Test
    void admin_canUnassignCoach() throws Exception {
        createUser("admin", Role.ADMIN);
        User trainee = createUser("trainee", Role.TRAINEE);
        User coach = createUser("coach", Role.COACH);
        trainee.setCoach(coach);
        userRepository.save(trainee);
        String token = login("admin");

        mockMvc.perform(put("/admin/users/{id}/coach", trainee.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"coachId": null}
                                """))
                .andExpect(status().isOk());

        User savedTrainee = userRepository.findById(trainee.getId()).orElseThrow();
        assertNull(savedTrainee.getCoach());
    }

    @Test
    void admin_changingCoachRoleUnassignsTraineesInDatabase() throws Exception {
        createUser("admin", Role.ADMIN);
        User coach = createUser("coach", Role.COACH);
        User trainee = createUser("trainee", Role.TRAINEE);
        trainee.setCoach(coach);
        userRepository.save(trainee);
        String token = login("admin");

        mockMvc.perform(put("/admin/users/{id}/role", coach.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role": "TRAINEE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("TRAINEE"));

        User savedCoach = userRepository.findById(coach.getId()).orElseThrow();
        User savedTrainee = userRepository.findById(trainee.getId()).orElseThrow();

        assertEquals(Role.TRAINEE, savedCoach.getRole());
        assertNull(savedTrainee.getCoach());
    }

    @Test
    void adminToken_losesAccessAfterRoleChange() throws Exception {
        User admin = createUser("admin", Role.ADMIN);
        String token = login("admin");

        mockMvc.perform(get("/admin/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        admin.setRole(Role.TRAINEE);
        userRepository.save(admin);

        mockMvc.perform(get("/admin/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void token_isRejectedAfterUserIsDeleted() throws Exception {
        User admin = createUser("admin", Role.ADMIN);
        String token = login("admin");

        userRepository.delete(admin);

        mockMvc.perform(get("/admin/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void coach_canSeeAssignedTraineeAndFoodEntries() throws Exception {
        User coach = createUser("coach", Role.COACH);
        User trainee = createUser("trainee", Role.TRAINEE);
        trainee.setCoach(coach);
        userRepository.save(trainee);

        FoodEntry entry = new FoodEntry();
        entry.setUser(trainee);
        entry.setFoodName("Apple");
        entry.setCalories(60);
        entry.setLogDate(LocalDate.of(2026, 12, 4));
        foodEntryRepository.save(entry);

        String token = login("coach");

        mockMvc.perform(get("/coach/trainees")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(trainee.getId()))
                .andExpect(jsonPath("$[0].name").value("trainee"))
                .andExpect(jsonPath("$[0].password").doesNotExist());

        mockMvc.perform(get("/coach/trainees/{id}/food-entries", trainee.getId())
                        .param("date", "2026-12-04")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].foodName").value("Apple"))
                .andExpect(jsonPath("$[0].calories").value(60));
    }

    @Test
    void coach_cannotSeeAnotherCoachsTrainee() throws Exception {
        createUser("coach-one", Role.COACH);
        User otherCoach = createUser("coach-two", Role.COACH);
        User trainee = createUser("trainee", Role.TRAINEE);
        trainee.setCoach(otherCoach);
        userRepository.save(trainee);

        String token = login("coach-one");

        mockMvc.perform(get("/coach/trainees")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mockMvc.perform(get("/coach/trainees/{id}/food-entries", trainee.getId())
                        .param("date", "2026-12-04")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/coach/trainees/{id}/diet-plan", trainee.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void trainee_cannotAccessCoachEndpoints() throws Exception {
        User trainee = createUser("trainee", Role.TRAINEE);
        String token = login("trainee");

        mockMvc.perform(get("/coach/trainees")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/coach/trainees/{id}/diet-plan", trainee.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/coach/trainees/{id}/food-entries", trainee.getId())
                        .param("date", "2026-12-04")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void coach_canSeeAssignedTraineesDietPlan() throws Exception {
        User coach = createUser("coach", Role.COACH);
        User trainee = createUser("trainee", Role.TRAINEE);
        trainee.setCoach(coach);
        userRepository.save(trainee);

        DietPlan diet = dietRepository.save(new DietPlan(
                null, 25, 80, 180, 75,
                Gender.MALE, ActivityLevel.MODERATE, Pace.NORMAL,
                2200, trainee
        ));

        String token = login("coach");

        mockMvc.perform(get("/coach/trainees/{id}/diet-plan", trainee.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(diet.getId()))
                .andExpect(jsonPath("$.userId").value(trainee.getId()))
                .andExpect(jsonPath("$.calorieTarget").value(2200));
    }

    @Test
    void coach_getsNotFoundWhenAssignedTraineeHasNoDietPlan() throws Exception {
        User coach = createUser("coach", Role.COACH);
        User trainee = createUser("trainee", Role.TRAINEE);
        trainee.setCoach(coach);
        userRepository.save(trainee);

        String token = login("coach");

        mockMvc.perform(get("/coach/trainees/{id}/diet-plan", trainee.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void admin_canSeeCoachsDietPlanAndFoodEntries() throws Exception {
        createUser("admin", Role.ADMIN);
        User coach = createUser("coach", Role.COACH);

        DietPlan diet = dietRepository.save(new DietPlan(
                null, 25, 80, 180, 75,
                Gender.MALE, ActivityLevel.MODERATE, Pace.NORMAL,
                2200, coach
        ));

        FoodEntry entry = new FoodEntry();
        entry.setUser(coach);
        entry.setFoodName("Apple");
        entry.setCalories(60);
        entry.setLogDate(LocalDate.of(2026, 12, 4));
        foodEntryRepository.save(entry);

        String token = login("admin");

        mockMvc.perform(get("/admin/users/{id}/diet-plan", coach.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(diet.getId()))
                .andExpect(jsonPath("$.userId").value(coach.getId()));

        mockMvc.perform(get("/admin/users/{id}/food-entries", coach.getId())
                        .param("date", "2026-12-04")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].foodName").value("Apple"))
                .andExpect(jsonPath("$[0].calories").value(60));
    }

    @Test
    void trainee_cannotSeeAnotherUsersDataThroughAdminEndpoints() throws Exception {
        createUser("trainee", Role.TRAINEE);
        User other = createUser("other", Role.COACH);
        String token = login("trainee");

        mockMvc.perform(get("/admin/users/{id}/diet-plan", other.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/users/{id}/food-entries", other.getId())
                        .param("date", "2026-12-04")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_getsNotFoundForUnknownUser() throws Exception {
        createUser("admin", Role.ADMIN);
        String token = login("admin");

        mockMvc.perform(get("/admin/users/{id}/diet-plan", 999999L)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/admin/users/{id}/food-entries", 999999L)
                        .param("date", "2026-12-04")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void admin_canUpdateUserName() throws Exception {
        createUser("admin", Role.ADMIN);
        User user = createUser("old-name", Role.TRAINEE);
        String token = login("admin");

        mockMvc.perform(put("/admin/users/{id}", user.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"name": "new-name"}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("new-name"))
                .andExpect(jsonPath("$.password").doesNotExist());

        assertEquals("new-name",
                userRepository.findById(user.getId()).orElseThrow().getName());
    }

    @Test
    void admin_cannotUseExistingNameOrBlankName() throws Exception {
        createUser("admin", Role.ADMIN);
        createUser("taken", Role.TRAINEE);
        User user = createUser("other", Role.TRAINEE);
        String token = login("admin");

        mockMvc.perform(put("/admin/users/{id}", user.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"name": "taken"}
                            """))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/admin/users/{id}", user.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"name": "   "}
                            """))
                .andExpect(status().isBadRequest());

        assertEquals("other",
                userRepository.findById(user.getId()).orElseThrow().getName());
    }

    @Test
    void admin_canDeleteUserWithDietPlanAndFoodEntries() throws Exception {
        createUser("admin", Role.ADMIN);
        User user = createUser("delete-me", Role.TRAINEE);
        User other = createUser("keep-me", Role.TRAINEE);

        DietPlan userDiet = dietRepository.save(new DietPlan(
                null, 25, 80, 180, 75,
                Gender.MALE, ActivityLevel.MODERATE, Pace.NORMAL, 2200, user));
        DietPlan otherDiet = dietRepository.save(new DietPlan(
                null, 30, 70, 170, 65,
                Gender.FEMALE, ActivityLevel.LIGHT, Pace.SLOW, 1900, other));

        FoodEntry userEntry = new FoodEntry();
        userEntry.setUser(user);
        userEntry.setFoodName("Apple");
        userEntry.setCalories(60);
        userEntry.setLogDate(LocalDate.of(2026, 12, 4));
        userEntry = foodEntryRepository.save(userEntry);

        FoodEntry otherEntry = new FoodEntry();
        otherEntry.setUser(other);
        otherEntry.setFoodName("Banana");
        otherEntry.setCalories(90);
        otherEntry.setLogDate(LocalDate.of(2026, 12, 4));
        otherEntry = foodEntryRepository.save(otherEntry);

        String token = login("admin");

        mockMvc.perform(delete("/admin/users/{id}", user.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        assertTrue(userRepository.findById(user.getId()).isEmpty());
        assertTrue(dietRepository.findById(userDiet.getId()).isEmpty());
        assertTrue(foodEntryRepository.findById(userEntry.getId()).isEmpty());

        assertTrue(userRepository.findById(other.getId()).isPresent());
        assertTrue(dietRepository.findById(otherDiet.getId()).isPresent());
        assertTrue(foodEntryRepository.findById(otherEntry.getId()).isPresent());
    }

    @Test
    void admin_deletingCoachKeepsTraineesAndRemovesCoachLink() throws Exception {
        createUser("admin", Role.ADMIN);
        User coach = createUser("coach", Role.COACH);
        User trainee = createUser("trainee", Role.TRAINEE);
        trainee.setCoach(coach);
        userRepository.save(trainee);
        String token = login("admin");

        mockMvc.perform(delete("/admin/users/{id}", coach.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        User savedTrainee = userRepository.findById(trainee.getId()).orElseThrow();
        assertNull(savedTrainee.getCoach());
    }

    @Test
    void admin_deleteUnknownUserReturnsNotFound() throws Exception {
        createUser("admin", Role.ADMIN);
        String token = login("admin");

        mockMvc.perform(delete("/admin/users/{id}", 999999L)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void trainee_cannotUpdateOrDeleteUsersThroughAdminEndpoints() throws Exception {
        User trainee = createUser("trainee", Role.TRAINEE);
        User other = createUser("other", Role.TRAINEE);
        String token = login("trainee");

        mockMvc.perform(put("/admin/users/{id}", other.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"name": "hacked"}
                            """))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/admin/users/{id}", other.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        assertTrue(userRepository.findById(other.getId()).isPresent());
        assertEquals("other",
                userRepository.findById(other.getId()).orElseThrow().getName());
    }
}