package com.shopwise.app.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.shopwise.app.entity.AppUser;
import com.shopwise.app.entity.Role;
import com.shopwise.app.repository.AppUserRepository;

/**
 * Crée au démarrage trois comptes de démonstration, un par rôle, s'ils
 * n'existent pas. Les mots de passe viennent de la configuration : ceux du
 * fichier application.properties ne servent qu'en local, on les remplace par
 * des variables d'environnement ailleurs.
 */
@Component
public class DemoUsersInitializer implements ApplicationRunner {

	private final AppUserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final String adminPassword;
	private final String merchantPassword;
	private final String userPassword;

	public DemoUsersInitializer(AppUserRepository userRepository, PasswordEncoder passwordEncoder,
			@Value("${shopwise.security.demo-users.admin-password}") String adminPassword,
			@Value("${shopwise.security.demo-users.merchant-password}") String merchantPassword,
			@Value("${shopwise.security.demo-users.user-password}") String userPassword) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.adminPassword = adminPassword;
		this.merchantPassword = merchantPassword;
		this.userPassword = userPassword;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		createIfMissing("admin", adminPassword, Role.ADMIN);
		createIfMissing("marie", merchantPassword, Role.MERCHANT);
		createIfMissing("client", userPassword, Role.USER);
	}

	private void createIfMissing(String username, String rawPassword, Role role) {
		if (!userRepository.existsByUsername(username)) {
			userRepository.save(new AppUser(username, passwordEncoder.encode(rawPassword), role));
		}
	}

}
