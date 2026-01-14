package com.scalar.db.transaction.consensuscommit; // 共识提交事务配置测试类所在的包路径，属于事务层的共识提交模块

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于编写可读性强的断言语句
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ的异常断言方法，用于验证抛出的异常类型和消息

import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB数据库配置类，用于包装和解析配置属性
import java.util.Properties; // 导入Java标准Properties类，用于存储键值对形式的配置项
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，标记测试方法

public class ConsensusCommitConfigTest { // 共识提交配置测试类，负责验证ConsensusCommitConfig类的配置加载逻辑和默认值

  @Test
  public void constructor_NoPropertiesGiven_ShouldLoadAsDefaultValues() { // 测试方法：当未提供任何配置属性时，构造函数应正确加载所有默认值
    // Arrange // 准备阶段：创建空的Properties对象，模拟未提供任何配置的情况
    Properties props = new Properties(); // 创建空的Properties对象，不包含任何配置项

    // Act // 执行阶段：使用空配置创建ConsensusCommitConfig实例
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装空Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证所有配置项是否正确加载为默认值
    assertThat(config.getIsolation()).isEqualTo(Isolation.SNAPSHOT); // 验证隔离级别默认值为SNAPSHOT（快照隔离）
    assertThat(config.getCoordinatorNamespace()).isNotPresent(); // 验证协调器命名空间默认为空（Optional不存在）
    assertThat(config.getParallelExecutorCount()).isEqualTo(128); // 验证并行执行器线程数默认值为128
    assertThat(config.isParallelPreparationEnabled()).isTrue(); // 验证并行准备阶段默认启用
    assertThat(config.isParallelValidationEnabled()).isTrue(); // 验证并行验证阶段默认启用
    assertThat(config.isParallelCommitEnabled()).isTrue(); // 验证并行提交阶段默认启用
    assertThat(config.isParallelRollbackEnabled()).isTrue(); // 验证并行回滚阶段默认启用
    assertThat(config.isAsyncCommitEnabled()).isFalse(); // 验证异步提交默认禁用
    assertThat(config.isAsyncRollbackEnabled()).isFalse(); // 验证异步回滚默认禁用
    assertThat(config.isCoordinatorWriteOmissionOnReadOnlyEnabled()).isTrue(); // 验证只读事务省略协调器写入默认启用
    assertThat(config.isOnePhaseCommitEnabled()).isFalse(); // 验证一阶段提交默认禁用
    assertThat(config.isParallelImplicitPreReadEnabled()).isTrue(); // 验证并行隐式预读默认启用
    assertThat(config.isIncludeMetadataEnabled()).isFalse(); // 验证包含元数据功能默认禁用
  }

  @Test
  public void constructor_PropertiesWithIsolationLevelGiven_ShouldLoadProperly() { // 测试方法：当提供隔离级别配置时，应正确加载指定的隔离级别
    // Arrange // 准备阶段：创建Properties对象并设置隔离级别为SERIALIZABLE
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty(ConsensusCommitConfig.ISOLATION_LEVEL, Isolation.SERIALIZABLE.toString()); // 设置隔离级别配置项为SERIALIZABLE（可串行化）

    // Act // 执行阶段：使用包含隔离级别配置的Properties创建ConsensusCommitConfig实例
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证隔离级别是否正确加载为SERIALIZABLE
    assertThat(config.getIsolation()).isEqualTo(Isolation.SERIALIZABLE); // 验证隔离级别配置是否正确加载为SERIALIZABLE
  }

  @Test
  public void constructor_PropertiesWithDeprecatedIsolationLevelGiven_ShouldLoadProperly() { // 测试方法：当使用已弃用的隔离级别配置键时，仍应正确加载配置（向后兼容性测试）
    // Arrange // 准备阶段：创建Properties对象并使用旧版配置键设置隔离级别
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty("scalar.db.isolation_level", Isolation.SERIALIZABLE.toString()); // 使用旧版配置键scalar.db.isolation_level设置隔离级别

    // Act // 执行阶段：使用包含旧版配置键的Properties创建ConsensusCommitConfig实例
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证即使使用旧版配置键，隔离级别仍能正确加载
    assertThat(config.getIsolation()).isEqualTo(Isolation.SERIALIZABLE); // 验证隔离级别配置是否正确加载为SERIALIZABLE
  }

  @Test
  public void constructor_UnsupportedIsolationGiven_ShouldThrowIllegalArgumentException() { // 测试方法：当提供不支持的隔离级别时，构造函数应抛出IllegalArgumentException异常
    // Arrange // 准备阶段：创建Properties对象并设置不支持的隔离级别
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty(ConsensusCommitConfig.ISOLATION_LEVEL, "READ_UNCOMMITTED"); // 设置不支持的隔离级别READ_UNCOMMITTED

    // Act Assert // 执行和断言阶段：验证创建配置对象时抛出IllegalArgumentException异常
    assertThatThrownBy(() -> new ConsensusCommitConfig(new DatabaseConfig(props))) // 使用AssertJ验证lambda表达式抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void constructor_PropertiesWithCoordinatorNamespaceGiven_ShouldLoadProperly() { // 测试方法：当提供协调器命名空间配置时，应正确加载指定的命名空间
    // Arrange // 准备阶段：创建Properties对象并设置协调器命名空间
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty(ConsensusCommitConfig.COORDINATOR_NAMESPACE, "changed_coordinator"); // 设置协调器命名空间为changed_coordinator

    // Act // 执行阶段：使用包含协调器命名空间配置的Properties创建ConsensusCommitConfig实例
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证协调器命名空间是否正确加载
    assertThat(config.getCoordinatorNamespace()).isPresent(); // 验证协调器命名空间Optional存在
    assertThat(config.getCoordinatorNamespace().get()).isEqualTo("changed_coordinator"); // 验证协调器命名空间的值为changed_coordinator
  }

  @Test
  public void constructor_ParallelExecutionRelatedPropertiesGiven_ShouldLoadProperly() { // 测试方法：当提供并行执行相关配置时，应正确加载所有并行执行配置项
    // Arrange // 准备阶段：创建Properties对象并设置所有并行执行相关配置
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty(ConsensusCommitConfig.PARALLEL_EXECUTOR_COUNT, "100"); // 设置并行执行器线程数为100
    props.setProperty(ConsensusCommitConfig.PARALLEL_PREPARATION_ENABLED, "false"); // 设置并行准备阶段禁用
    props.setProperty(ConsensusCommitConfig.PARALLEL_VALIDATION_ENABLED, "false"); // 设置并行验证阶段禁用
    props.setProperty(ConsensusCommitConfig.PARALLEL_COMMIT_ENABLED, "false"); // 设置并行提交阶段禁用
    props.setProperty(ConsensusCommitConfig.PARALLEL_ROLLBACK_ENABLED, "false"); // 设置并行回滚阶段禁用

    // Act // 执行阶段：使用包含并行执行配置的Properties创建ConsensusCommitConfig实例
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证所有并行执行配置项是否正确加载
    assertThat(config.getParallelExecutorCount()).isEqualTo(100); // 验证并行执行器线程数是否为100
    assertThat(config.isParallelPreparationEnabled()).isFalse(); // 验证并行准备阶段是否禁用
    assertThat(config.isParallelValidationEnabled()).isFalse(); // 验证并行验证阶段是否禁用
    assertThat(config.isParallelCommitEnabled()).isFalse(); // 验证并行提交阶段是否禁用
    assertThat(config.isParallelRollbackEnabled()).isFalse(); // 验证并行回滚阶段是否禁用
  }

  @Test
  public void
      constructor_ParallelExecutionRelatedPropertiesWithoutParallelValidationAndParallelRollbackPropertyGiven_ShouldUseParallelCommitValueForParallelValidationAndParallelRollback() { // 测试方法：当未提供并行验证和并行回滚配置时，应使用并行提交的值作为默认值
    // Arrange // 准备阶段：创建Properties对象，仅设置部分并行执行配置（不设置validation和rollback）
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty(ConsensusCommitConfig.PARALLEL_EXECUTOR_COUNT, "100"); // 设置并行执行器线程数为100
    props.setProperty(ConsensusCommitConfig.PARALLEL_PREPARATION_ENABLED, "true"); // 设置并行准备阶段启用
    props.setProperty(ConsensusCommitConfig.PARALLEL_COMMIT_ENABLED, "false"); // 设置并行提交阶段禁用

    // Act // 执行阶段：使用Properties创建ConsensusCommitConfig实例，验证默认值行为
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证未明确设置的配置项是否正确使用了parallel commit的值
    assertThat(config.getParallelExecutorCount()).isEqualTo(100); // 验证并行执行器线程数是否为100
    assertThat(config.isParallelPreparationEnabled()).isTrue(); // 验证并行准备阶段是否启用
    assertThat(config.isParallelValidationEnabled()).isFalse(); // 验证并行验证阶段是否使用了parallel commit的值false
    assertThat(config.isParallelCommitEnabled()).isFalse(); // 验证并行提交阶段是否禁用
    assertThat(config.isParallelRollbackEnabled()).isFalse(); // 验证并行回滚阶段是否使用了parallel commit的值false
  }

  @Test
  public void constructor_AsyncExecutionRelatedPropertiesGiven_ShouldLoadProperly() { // 测试方法：当提供异步执行相关配置时，应正确加载所有异步执行配置项
    // Arrange // 准备阶段：创建Properties对象并设置所有异步执行相关配置
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty(ConsensusCommitConfig.ASYNC_COMMIT_ENABLED, "true"); // 设置异步提交启用
    props.setProperty(ConsensusCommitConfig.ASYNC_ROLLBACK_ENABLED, "true"); // 设置异步回滚启用

    // Act // 执行阶段：使用包含异步执行配置的Properties创建ConsensusCommitConfig实例
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证所有异步执行配置项是否正确加载
    assertThat(config.isAsyncCommitEnabled()).isTrue(); // 验证异步提交是否启用
    assertThat(config.isAsyncRollbackEnabled()).isTrue(); // 验证异步回滚是否启用
  }

  @Test
  public void
      constructor_AsyncExecutionRelatedPropertiesWithoutAsyncRollbackPropertyGiven_ShouldUseAsyncCommitValueForAsyncRollback() { // 测试方法：当未提供异步回滚配置时，应使用异步提交的值作为默认值
    // Arrange // 准备阶段：创建Properties对象，仅设置异步提交配置（不设置async rollback）
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty(ConsensusCommitConfig.ASYNC_COMMIT_ENABLED, "false"); // 设置异步提交禁用

    // Act // 执行阶段：使用Properties创建ConsensusCommitConfig实例，验证默认值行为
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证未明确设置的async rollback是否正确使用了async commit的值
    assertThat(config.isAsyncCommitEnabled()).isFalse(); // 验证异步提交是否禁用
    assertThat(config.isAsyncRollbackEnabled()).isFalse(); // 验证异步回滚是否使用了async commit的值false
  }

  @Test
  public void
      constructor_PropertiesWithCoordinatorWriteOmissionOnReadOnlyEnabledGiven_ShouldLoadProperly() { // 测试方法：当提供只读事务省略协调器写入配置时，应正确加载该配置
    // Arrange // 准备阶段：创建Properties对象并设置只读事务省略协调器写入配置
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty(
        ConsensusCommitConfig.COORDINATOR_WRITE_OMISSION_ON_READ_ONLY_ENABLED, "false"); // 设置只读事务省略协调器写入为禁用

    // Act // 执行阶段：使用包含该配置的Properties创建ConsensusCommitConfig实例
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证只读事务省略协调器写入配置是否正确加载
    assertThat(config.isCoordinatorWriteOmissionOnReadOnlyEnabled()).isFalse(); // 验证只读事务省略协调器写入是否禁用
  }

  @Test
  public void constructor_PropertiesWithOnePhaseCommitEnabledGiven_ShouldLoadProperly() { // 测试方法：当提供一阶段提交配置时，应正确加载该配置
    // Arrange // 准备阶段：创建Properties对象并设置一阶段提交配置
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty(ConsensusCommitConfig.ONE_PHASE_COMMIT_ENABLED, "true"); // 设置一阶段提交启用

    // Act // 执行阶段：使用包含一阶段提交配置的Properties创建ConsensusCommitConfig实例
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证一阶段提交配置是否正确加载
    assertThat(config.isOnePhaseCommitEnabled()).isTrue(); // 验证一阶段提交是否启用
  }

  @Test
  public void constructor_PropertiesWithParallelImplicitPreReadEnabledGiven_ShouldLoadProperly() { // 测试方法：当提供并行隐式预读配置时，应正确加载该配置
    // Arrange // 准备阶段：创建Properties对象并设置并行隐式预读配置
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty(ConsensusCommitConfig.PARALLEL_IMPLICIT_PRE_READ, "false"); // 设置并行隐式预读禁用

    // Act // 执行阶段：使用包含并行隐式预读配置的Properties创建ConsensusCommitConfig实例
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证并行隐式预读配置是否正确加载
    assertThat(config.isParallelImplicitPreReadEnabled()).isFalse(); // 验证并行隐式预读是否禁用
  }

  @Test
  public void constructor_PropertiesWithIncludeMetadataEnabledGiven_ShouldLoadProperly() { // 测试方法：当提供包含元数据配置时，应正确加载该配置
    // Arrange // 准备阶段：创建Properties对象并设置包含元数据配置
    Properties props = new Properties(); // 创建Properties对象用于存储配置
    props.setProperty(ConsensusCommitConfig.INCLUDE_METADATA_ENABLED, "true"); // 设置包含元数据启用

    // Act // 执行阶段：使用包含元数据配置的Properties创建ConsensusCommitConfig实例
    ConsensusCommitConfig config = new ConsensusCommitConfig(new DatabaseConfig(props)); // 通过DatabaseConfig包装Properties并创建ConsensusCommitConfig对象

    // Assert // 断言阶段：验证包含元数据配置是否正确加载
    assertThat(config.isIncludeMetadataEnabled()).isTrue(); // 验证包含元数据是否启用
  }
}
