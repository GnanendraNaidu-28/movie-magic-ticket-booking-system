package com.moviemagic.api.security;

import com.moviemagic.api.entity.UserEntity;
import com.moviemagic.api.repository.UserRepository;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

  private final UserRepository userRepository;

  public CustomUserDetailsService(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  @Override
  public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
    UserEntity user =
        userRepository
            .findByEmailIgnoreCaseOrUsernameIgnoreCase(identifier, identifier)
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + identifier));

    return new User(
        user.getEmail(),
        user.getPasswordHash(),
        List.of(new SimpleGrantedAuthority(user.getRole().name())));
  }
}
