package io.github.org4j.foureyes.config;

import io.github.org4j.foureyes.constant.FourEyesConstants;
import io.github.org4j.foureyes.entity.ApprovalRequest;
import io.github.org4j.foureyes.mapper.FourEyesMapper;
import io.github.org4j.foureyes.property.FourEyesProperties;
import io.github.org4j.foureyes.repository.ApprovalRequestRepository;
import io.github.org4j.foureyes.service.FourEyes;
import io.github.org4j.foureyes.service.FourEyesAction;
import io.github.org4j.foureyes.service.Staff;
import io.github.org4j.foureyes.service.impl.FourEyesImpl;
import io.github.org4j.foureyes.service.impl.SecurityStaff;
import jakarta.persistence.EntityManagerFactory;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@AutoConfiguration
@ConditionalOnProperty(
    prefix = FourEyesConstants.PROPERTIES_PREFIX,
    name = "entity-manager-factory")
@EnableConfigurationProperties(FourEyesProperties.class)
public class FourEyesAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  FourEyes fourEyes(
      FourEyesProperties properties,
      BeanFactory beans,
      List<FourEyesAction> actions,
      Staff staff,
      ApplicationEventPublisher events,
      ObjectProvider<Clock> clock) {
    return new FourEyesImpl(
        repository(properties, beans),
        actions.stream().collect(Collectors.toMap(FourEyesAction::name, Function.identity())),
        staff,
        new TransactionTemplate(
            beans.getBean(properties.transactionManager(), PlatformTransactionManager.class)),
        events,
        new FourEyesMapper(),
        clock.getIfAvailable(Clock::systemUTC));
  }

  private static ApprovalRequestRepository repository(
      FourEyesProperties properties, BeanFactory beans) {
    JpaRepositoryFactoryBean<ApprovalRequestRepository, ApprovalRequest, UUID> factory =
        new JpaRepositoryFactoryBean<>(ApprovalRequestRepository.class);
    factory.setEntityManager(
        SharedEntityManagerCreator.createSharedEntityManager(
            beans.getBean(properties.entityManagerFactory(), EntityManagerFactory.class)));
    factory.setTransactionManager(properties.transactionManager());
    factory.setBeanFactory(beans);
    factory.afterPropertiesSet();
    return factory.getObject();
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass(name = FourEyesConstants.CURRENT_USER)
  static class SecurityStaffConfiguration {

    @Bean
    @ConditionalOnMissingBean
    Staff fourEyesStaff() {
      return new SecurityStaff();
    }
  }
}
