package com.skillswap.service;
import com.skillswap.entity.*;
import com.skillswap.repository.*;
import java.time.*;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Configuration
@Profile({"local & local-admin & !prod & !production", "docker-local & docker-admin & !prod & !production"})
class LocalAdminBootstrap {
    @Bean ApplicationRunner provisionLocalAdministrator(AdministratorProvisioner provisioner,
            @Value("${SKILLSWAP_BOOTSTRAP_ADMIN_USERNAME:}") String username) {
        return args -> {
            if(username.isBlank())throw new IllegalStateException("Local administrator username is required.");
            provisioner.promote(username.strip().toLowerCase(Locale.ROOT));
        };
    }
}
@Service
class AdministratorProvisioner {
    private final UserRepository users; private final RoleRepository roles;
    private final RefreshTokenRepository tokens; private final AdminAuditService audit; private final Clock clock;
    AdministratorProvisioner(UserRepository u,RoleRepository r,RefreshTokenRepository t,AdminAuditService a,Clock c){
        users=u;roles=r;tokens=t;audit=a;clock=c;
    }
    @Transactional public void promote(String username) {
        com.skillswap.entity.Role role=roles.lockRole(UserRole.ADMIN).orElseThrow();
        User candidate=users.findByUsername(username).flatMap(u->users.lockById(u.getId()))
            .filter(User::isActive).orElseThrow(()->new IllegalStateException("An active local account is required."));
        if(candidate.getRole().getName()==UserRole.ADMIN)return;
        candidate.bootstrapAdministrator(role);
        tokens.revokeUser(candidate.getId(),LocalDateTime.ofInstant(clock.instant(),ZoneOffset.UTC));
        audit.record(candidate.getId(),"LOCAL_ADMIN_BOOTSTRAP","USER",candidate.getId(),null,"Local administrator provisioned.");
    }
}

