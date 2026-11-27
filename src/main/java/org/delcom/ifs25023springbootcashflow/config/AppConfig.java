package org.delcom.ifs25023springbootcashflow.config;

import org.delcom.ifs25023springbootcashflow.adapter.ai.OpenAiFinanceService;
import org.delcom.ifs25023springbootcashflow.adapter.presenter.FinancePresenter;
import org.delcom.ifs25023springbootcashflow.adapter.repository.JdbcTransactionRepository;
import org.delcom.ifs25023springbootcashflow.adapter.repository.JdbcUserRepository;
import org.delcom.ifs25023springbootcashflow.adapter.repository.SchemaInitializer;
import org.delcom.ifs25023springbootcashflow.adapter.storage.FileStorage;
import org.delcom.ifs25023springbootcashflow.domain.repository.IFinanceAiService;
import org.delcom.ifs25023springbootcashflow.domain.repository.ITransactionRepository;
import org.delcom.ifs25023springbootcashflow.domain.repository.IUserRepository;
import org.delcom.ifs25023springbootcashflow.usecase.AuthUseCase;
import org.delcom.ifs25023springbootcashflow.usecase.FinanceAiUseCase;
import org.delcom.ifs25023springbootcashflow.usecase.FinanceUseCase;
import org.delcom.ifs25023springbootcashflow.usecase.UserUseCase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.sql.DataSource;

/** Composition root: seluruh wiring bean dilakukan di sini, bukan tersebar di view. */
@Configuration
public class AppConfig {

    private static final long DB_CONNECTION_TIMEOUT_MS = 5000;

    @Bean
    public DataSource dataSource(
            @Value("${spring.datasource.url}") String url,
            @Value("${spring.datasource.username}") String username,
            @Value("${spring.datasource.password:}") String password,
            @Value("${app.fallback-database-url}") String fallbackUrl
    ) {
        return DataSourceFactory.create(url, username, password, fallbackUrl, DB_CONNECTION_TIMEOUT_MS);
    }

    @Bean
    public IUserRepository userRepository(DataSource dataSource) {
        SchemaInitializer.initialize(dataSource);
        return new JdbcUserRepository(dataSource);
    }

    @Bean
    public ITransactionRepository transactionRepository(DataSource dataSource, IUserRepository userRepository) {
        // Bergantung pada userRepository agar skema (users + transactions) pasti sudah dibuat.
        return new JdbcTransactionRepository(dataSource);
    }

    @Bean
    public AuthUseCase authUseCase(IUserRepository userRepository) {
        return new AuthUseCase(userRepository);
    }

    @Bean
    public UserUseCase userUseCase(IUserRepository userRepository) {
        return new UserUseCase(userRepository);
    }

    @Bean
    public FinanceUseCase financeUseCase(ITransactionRepository transactionRepository) {
        return new FinanceUseCase(transactionRepository);
    }

    @Bean
    public IFinanceAiService financeAiService(
            @Value("${app.openai.endpoint:}") String endpoint,
            @Value("${app.openai.key:}") String key,
            @Value("${app.openai.model:}") String model
    ) {
        return new OpenAiFinanceService(endpoint, key, model);
    }

    @Bean
    public FinanceAiUseCase financeAiUseCase(IFinanceAiService financeAiService,
                                             ITransactionRepository transactionRepository) {
        return new FinanceAiUseCase(financeAiService, transactionRepository);
    }

    @Bean
    public FinancePresenter financePresenter() {
        return new FinancePresenter();
    }

    @Bean
    public FileStorage fileStorage(@Value("${app.upload-dir}") String uploadDir) {
        return new FileStorage(uploadDir);
    }

    @Bean
    public ApplicationRunner seedRootAdmin(
            AuthUseCase authUseCase,
            @Value("${app.root-username}") String rootUsername,
            @Value("${app.root-password}") String rootPassword
    ) {
        return args -> authUseCase.ensureRootAdmin(rootUsername, rootPassword);
    }

    @Bean
    public WebMvcConfigurer uploadsResourceConfigurer(FileStorage fileStorage) {
        return new WebMvcConfigurer() {
            @Override
            public void addResourceHandlers(ResourceHandlerRegistry registry) {
                // Path root tidak pernah berakhiran separator, jadi cukup tambah satu "/" (tanpa regex).
                String location = "file:" + fileStorage.getRoot().toString().replace('\\', '/') + "/";
                registry.addResourceHandler("/uploads/**").addResourceLocations(location);
            }
        };
    }
}