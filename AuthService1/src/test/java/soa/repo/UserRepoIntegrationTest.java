package soa.repo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import soa.model.User;

@DataJpaTest
@ActiveProfiles("test")
class UserRepoIntegrationTest {

    @Autowired
    private UserRepo userRepo;

    @Test
    @DisplayName("UserRepo: save and findByEmail returns persisted user")
    void saveAndFindByEmail_ShouldWorkCorrectly() {
        User user = new User("Bob", "bob@example.com", "hash123", "USER");
        User saved = userRepo.save(user);

        assertThat(saved.getId()).isNotNull();

        Optional<User> found = userRepo.findByEmail("bob@example.com");
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Bob");
        assertThat(found.get().getRole()).isEqualTo("USER");
    }

    @Test
    @DisplayName("UserRepo: findByEmail returns empty when email does not exist")
    void findByEmail_WhenNotFound_ShouldReturnEmpty() {
        Optional<User> found = userRepo.findByEmail("nonexistent@example.com");
        assertThat(found).isEmpty();
    }
}
