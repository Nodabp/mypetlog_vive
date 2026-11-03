package com.mypetlog.mypetlogadmin.config;

import com.mypetlog.entity.user.Users;
import com.mypetlog.mypetlogadmin.login.loginDto.UserWithRoleDTO;
import com.mypetlog.mypetlogadmin.login.security.CustomAdminUserDetailsService;
import com.mypetlog.mypetlogadmin.repository.user.UserAdminRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminAccountIdentityTest {
    private final UserAdminRepository repository=mock(UserAdminRepository.class);
    private final CustomAdminUserDetailsService accounts=new CustomAdminUserDetailsService(repository);
    private final String email="synthetic-identity@example.invalid";
    private Users user(long id) {
        var user=Users.builder().email(email).passwordHash("synthetic-hash").enabled(true).locked(false).build();
        user.setId(id);return user;
    }
    private UserWithRoleDTO row(Users user,String role){return new UserWithRoleDTO(user,role,"Synthetic role");}

    @Test void oneAccountCanRetainMultipleRoles() {
        var user=user(1);
        when(repository.findUserWithRoles(email)).thenReturn(List.of(row(user,"USER"),row(user,"ADMIN")));
        var details=accounts.loadUserByUsername(email);
        assertEquals(java.util.Set.of("ROLE_USER","ROLE_ADMIN"),details.getAuthorities().stream()
                .map(Object::toString).collect(java.util.stream.Collectors.toSet()));
        assertEquals("synthetic-hash",details.getPassword());assertTrue(details.isEnabled());assertTrue(details.isAccountNonLocked());
    }
    @Test void differentAccountsCannotBlendPasswordsAndAuthority() {
        when(repository.findUserWithRoles(email)).thenReturn(List.of(row(user(1),"USER"),row(user(2),"ADMIN")));
        var error=assertThrows(UsernameNotFoundException.class,()->accounts.loadUserByUsername(email));
        assertFalse(error.getMessage().contains(email));
    }
    @Test void missingIdentityDoesNotAuthenticate() {
        when(repository.findUserWithRoles(email)).thenReturn(List.of());
        assertThrows(UsernameNotFoundException.class,()->accounts.loadUserByUsername(email));
    }
    @Test void missingPasswordDoesNotAuthenticate() {
        for(String password:java.util.Arrays.asList(null,""," ")) {
            var user=user(1);user.setPasswordHash(password);
            when(repository.findUserWithRoles(email)).thenReturn(List.of(row(user,"ADMIN")));
            assertThrows(UsernameNotFoundException.class,()->accounts.loadUserByUsername(email));
        }
    }
    @Test void missingIdentifierDoesNotAuthenticate() {
        var user=user(1);user.setId(null);
        when(repository.findUserWithRoles(email)).thenReturn(List.of(row(user,"ADMIN")));
        assertThrows(UsernameNotFoundException.class,()->accounts.loadUserByUsername(email));
    }
    @Test void disabledLockedOrMissingFlagsRemainClosed() {
        var user=user(1);user.setEnabled(false);user.setLocked(true);
        when(repository.findUserWithRoles(email)).thenReturn(List.of(row(user,"ADMIN")));
        var details=accounts.loadUserByUsername(email);assertFalse(details.isEnabled());assertFalse(details.isAccountNonLocked());
        user.setEnabled(null);user.setLocked(null);
        details=accounts.loadUserByUsername(email);assertFalse(details.isEnabled());assertFalse(details.isAccountNonLocked());
    }
}
