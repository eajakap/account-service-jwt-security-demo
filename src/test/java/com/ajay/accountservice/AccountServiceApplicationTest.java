package com.ajay.accountservice;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

class AccountServiceApplicationTest {
  @Test
  void mainBootstrapsApplicationWithSuppliedArguments() {
    String[] args = {"--spring.profiles.active=local", "--server.port=0"};
    var context = mock(ConfigurableApplicationContext.class);

    try (var springApplication = mockStatic(SpringApplication.class)) {
      springApplication.when(() -> SpringApplication.run(AccountServiceApplication.class, args))
          .thenReturn(context);

      AccountServiceApplication.main(args);

      springApplication.verify(() -> SpringApplication.run(AccountServiceApplication.class, args));
      springApplication.verifyNoMoreInteractions();
    }
  }
}
