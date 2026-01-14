package com.scalar.db.storage.multistorage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.scalar.db.config.DatabaseConfig;
import java.util.Collections;
import java.util.Properties;
import org.junit.jupiter.api.Test;

public class MultiStorageConfigTest { // 多存储配置测试类，用于验证MultiStorageConfig类的配置加载和验证逻辑，确保多存储环境下的配置正确性

  @Test
  public void constructor_AllPropertiesGiven_ShouldLoadProperly() { // 测试方法：验证当提供所有必需属性时，MultiStorageConfig构造函数能够正确加载配置
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 设置存储类型为multi-storage，表示使用多存储模式

    props.setProperty(MultiStorageConfig.STORAGES, "cassandra,mysql"); // 配置存储列表，包含cassandra和mysql两个存储
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.storage", "cassandra"); // 为cassandra存储设置存储类型为cassandra
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.contact_points", "localhost"); // 设置cassandra的连接点为localhost
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.contact_port", "7000"); // 设置cassandra的连接端口为7000
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.username", "cassandra"); // 设置cassandra的用户名为cassandra
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.password", "cassandra"); // 设置cassandra的密码为cassandra
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.storage", "jdbc"); // 为mysql存储设置存储类型为jdbc
    props.setProperty(
        MultiStorageConfig.STORAGES + ".mysql.contact_points", "jdbc:mysql://localhost:3306/"); // 设置mysql的JDBC连接字符串
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.username", "root"); // 设置mysql的用户名为root
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.password", "mysql"); // 设置mysql的密码为mysql

    props.setProperty(
        MultiStorageConfig.TABLE_MAPPING,
        "user.order:cassandra,user.customer:mysql,coordinator.state:cassandra"); // 配置表到存储的映射关系，指定不同表使用不同的存储

    props.setProperty(
        MultiStorageConfig.NAMESPACE_MAPPING, "namespace1:cassandra,namespace2:mysql"); // 配置命名空间到存储的映射关系，指定不同命名空间使用不同的存储

    props.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "cassandra"); // 设置默认存储为cassandra，当表或命名空间未明确指定存储时使用

    // Global properties for all storages
    props.setProperty(DatabaseConfig.SYSTEM_NAMESPACE_NAME, "system_ns"); // 设置系统命名空间名称为system_ns，该属性会应用到所有存储
    props.setProperty(DatabaseConfig.CROSS_PARTITION_SCAN, "true"); // 启用跨分区扫描功能，该属性会应用到所有存储

    // Act
    MultiStorageConfig config = new MultiStorageConfig(new DatabaseConfig(props)); // 使用配置属性创建MultiStorageConfig实例，触发配置加载和验证

    // Assert
    assertThat(config.getDatabasePropertiesMap().size()).isEqualTo(2); // 验证数据库属性映射中包含2个存储配置（cassandra和mysql）

    assertThat(config.getDatabasePropertiesMap().containsKey("cassandra")).isTrue(); // 验证数据库属性映射中包含cassandra存储的配置
    DatabaseConfig c = new DatabaseConfig(config.getDatabasePropertiesMap().get("cassandra")); // 从映射中获取cassandra的配置属性并创建DatabaseConfig实例
    assertThat(c.getStorage()).isEqualTo("cassandra"); // 验证cassandra的存储类型为cassandra
    assertThat(c.getContactPoints()).isEqualTo(Collections.singletonList("localhost")); // 验证cassandra的连接点为localhost
    assertThat(c.getContactPort()).isEqualTo(7000); // 验证cassandra的连接端口为7000
    assertThat(c.getUsername().isPresent()).isTrue(); // 验证cassandra的用户名存在
    assertThat(c.getUsername().get()).isEqualTo("cassandra"); // 验证cassandra的用户名为cassandra
    assertThat(c.getPassword().isPresent()).isTrue(); // 验证cassandra的密码存在
    assertThat(c.getPassword().get()).isEqualTo("cassandra"); // 验证cassandra的密码为cassandra
    assertThat(c.getSystemNamespaceName()).isEqualTo("system_ns"); // 验证cassandra的系统命名空间名称为system_ns
    assertThat(c.isCrossPartitionScanEnabled()).isTrue(); // 验证cassandra启用了跨分区扫描功能

    assertThat(config.getDatabasePropertiesMap().containsKey("mysql")).isTrue(); // 验证数据库属性映射中包含mysql存储的配置
    c = new DatabaseConfig(config.getDatabasePropertiesMap().get("mysql")); // 从映射中获取mysql的配置属性并创建DatabaseConfig实例
    assertThat(c.getStorage()).isEqualTo("jdbc"); // 验证mysql的存储类型为jdbc
    assertThat(c.getContactPoints())
        .isEqualTo(Collections.singletonList("jdbc:mysql://localhost:3306/")); // 验证mysql的连接点为JDBC连接字符串
    assertThat(c.getUsername().isPresent()).isTrue(); // 验证mysql的用户名存在
    assertThat(c.getUsername().get()).isEqualTo("root"); // 验证mysql的用户名为root
    assertThat(c.getPassword().isPresent()).isTrue(); // 验证mysql的密码存在
    assertThat(c.getPassword().get()).isEqualTo("mysql"); // 验证mysql的密码为mysql
    assertThat(c.getSystemNamespaceName()).isEqualTo("system_ns"); // 验证mysql的系统命名空间名称为system_ns
    assertThat(c.isCrossPartitionScanEnabled()).isTrue(); // 验证mysql启用了跨分区扫描功能

    assertThat(config.getTableStorageMap().size()).isEqualTo(3); // 验证表到存储的映射包含3个表
    assertThat(config.getTableStorageMap().get("user.order")).isEqualTo("cassandra"); // 验证user.order表映射到cassandra存储
    assertThat(config.getTableStorageMap().get("user.customer")).isEqualTo("mysql"); // 验证user.customer表映射到mysql存储
    assertThat(config.getTableStorageMap().get("coordinator.state")).isEqualTo("cassandra"); // 验证coordinator.state表映射到cassandra存储

    assertThat(config.getNamespaceStorageMap().size()).isEqualTo(2); // 验证命名空间到存储的映射包含2个命名空间
    assertThat(config.getNamespaceStorageMap().get("namespace1")).isEqualTo("cassandra"); // 验证namespace1命名空间映射到cassandra存储
    assertThat(config.getNamespaceStorageMap().get("namespace2")).isEqualTo("mysql"); // 验证namespace2命名空间映射到mysql存储

    assertThat(config.getDefaultStorage()).isEqualTo("cassandra"); // 验证默认存储为cassandra
  }

  @Test
  public void constructor_WrongStorageNameGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当存储名称错误时，构造函数应抛出IllegalArgumentException异常
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.STORAGE, "aaa"); // 设置错误的存储类型为aaa，应该是multi-storage

    props.setProperty(MultiStorageConfig.STORAGES, "cassandra,mysql"); // 配置存储列表
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.storage", "cassandra"); // 配置cassandra存储
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.contact_points", "localhost"); // 配置cassandra连接点
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.contact_port", "7000"); // 配置cassandra端口
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.username", "cassandra"); // 配置cassandra用户名
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.password", "cassandra"); // 配置cassandra密码
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.storage", "jdbc"); // 配置mysql存储类型
    props.setProperty(
        MultiStorageConfig.STORAGES + ".mysql.contact_points", "jdbc:mysql://localhost:3306/"); // 配置mysql连接字符串
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.username", "root"); // 配置mysql用户名
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.password", "mysql"); // 配置mysql密码

    props.setProperty(
        MultiStorageConfig.TABLE_MAPPING,
        "user.order:cassandra,user.customer:mysql,coordinator.state:cassandra"); // 配置表映射

    props.setProperty(
        MultiStorageConfig.NAMESPACE_MAPPING, "namespace1:cassandra,namespace2:mysql"); // 配置命名空间映射

    props.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "cassandra"); // 配置默认存储

    // Act Assert
    assertThatThrownBy(() -> new MultiStorageConfig(new DatabaseConfig(props))) // 验证创建MultiStorageConfig实例时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void
      constructor_NonExistentStorageGivenInTableMapping_ShouldThrowIllegalArgumentException() { // 测试方法：验证当表映射中引用了不存在的存储时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 设置存储类型为multi-storage

    props.setProperty(MultiStorageConfig.STORAGES, "cassandra,mysql"); // 配置存储列表为cassandra和mysql
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.storage", "cassandra"); // 配置cassandra存储
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.contact_points", "localhost"); // 配置cassandra连接点
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.contact_port", "7000"); // 配置cassandra端口
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.username", "cassandra"); // 配置cassandra用户名
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.password", "cassandra"); // 配置cassandra密码
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.storage", "jdbc"); // 配置mysql存储类型
    props.setProperty(
        MultiStorageConfig.STORAGES + ".mysql.contact_points", "jdbc:mysql://localhost:3306/"); // 配置mysql连接字符串
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.username", "root"); // 配置mysql用户名
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.password", "mysql"); // 配置mysql密码

    props.setProperty(
        MultiStorageConfig.TABLE_MAPPING,
        "user.order:cassandra,user.customer:mysql,"
            + "coordinator.state:dynamo"); // 配置表映射，其中coordinator.state引用了不存在的dynamo存储

    props.setProperty(
        MultiStorageConfig.NAMESPACE_MAPPING, "namespace1:cassandra,namespace2:mysql"); // 配置命名空间映射

    props.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "cassandra"); // 配置默认存储

    // Act Assert
    assertThatThrownBy(() -> new MultiStorageConfig(new DatabaseConfig(props))) // 验证创建MultiStorageConfig实例时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void
      constructor_NonExistentStorageGivenInNamespaceMapping_ShouldThrowIllegalArgumentException() { // 测试方法：验证当命名空间映射中引用了不存在的存储时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 设置存储类型为multi-storage

    props.setProperty(MultiStorageConfig.STORAGES, "cassandra,mysql"); // 配置存储列表为cassandra和mysql
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.storage", "cassandra"); // 配置cassandra存储
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.contact_points", "localhost"); // 配置cassandra连接点
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.contact_port", "7000"); // 配置cassandra端口
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.username", "cassandra"); // 配置cassandra用户名
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.password", "cassandra"); // 配置cassandra密码
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.storage", "jdbc"); // 配置mysql存储类型
    props.setProperty(
        MultiStorageConfig.STORAGES + ".mysql.contact_points", "jdbc:mysql://localhost:3306/"); // 配置mysql连接字符串
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.username", "root"); // 配置mysql用户名
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.password", "mysql"); // 配置mysql密码

    props.setProperty(
        MultiStorageConfig.TABLE_MAPPING,
        "user.order:cassandra,user.customer:mysql,coordinator.state:cassandra"); // 配置表映射

    props.setProperty(
        MultiStorageConfig.NAMESPACE_MAPPING,
        "namespace1:cassandra,namespace2:dynamo"); // 配置命名空间映射，其中namespace2引用了不存在的dynamo存储

    props.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "cassandra"); // 配置默认存储

    // Act Assert
    assertThatThrownBy(() -> new MultiStorageConfig(new DatabaseConfig(props))) // 验证创建MultiStorageConfig实例时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void constructor_NonExistentStorageForDefaultGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当默认存储引用了不存在的存储时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 设置存储类型为multi-storage

    props.setProperty(MultiStorageConfig.STORAGES, "cassandra,mysql"); // 配置存储列表为cassandra和mysql
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.storage", "cassandra"); // 配置cassandra存储
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.contact_points", "localhost"); // 配置cassandra连接点
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.contact_port", "7000"); // 配置cassandra端口
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.username", "cassandra"); // 配置cassandra用户名
    props.setProperty(MultiStorageConfig.STORAGES + ".cassandra.password", "cassandra"); // 配置cassandra密码
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.storage", "jdbc"); // 配置mysql存储类型
    props.setProperty(
        MultiStorageConfig.STORAGES + ".mysql.contact_points", "jdbc:mysql://localhost:3306/"); // 配置mysql连接字符串
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.username", "root"); // 配置mysql用户名
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.password", "mysql"); // 配置mysql密码

    props.setProperty(
        MultiStorageConfig.TABLE_MAPPING,
        "user.order:cassandra,user.customer:mysql,coordinator.state:cassandra"); // 配置表映射

    props.setProperty(
        MultiStorageConfig.NAMESPACE_MAPPING, "namespace1:cassandra,namespace2:mysql"); // 配置命名空间映射

    props.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "dynamo"); // 配置默认存储为不存在的dynamo存储

    // Act Assert
    assertThatThrownBy(() -> new MultiStorageConfig(new DatabaseConfig(props))) // 验证创建MultiStorageConfig实例时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  public void constructor_NestedMultiStorageGiven_ShouldThrowIllegalArgumentException() { // 测试方法：验证当嵌套使用multi-storage时，构造函数应抛出IllegalArgumentException异常
    // Arrange
    Properties props = new Properties(); // 创建Properties对象用于存储配置属性
    props.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 设置存储类型为multi-storage

    props.setProperty(MultiStorageConfig.STORAGES, "db,mysql"); // 配置存储列表为db和mysql
    props.setProperty(MultiStorageConfig.STORAGES + ".db.storage", "multis-torage"); // 配置db存储类型为multis-torage（故意拼写错误，意图是multi-storage），形成嵌套多存储
    props.setProperty(MultiStorageConfig.STORAGES + ".db.contact_points", "localhost"); // 配置db的连接点
    props.setProperty(MultiStorageConfig.STORAGES + ".db.username", "user"); // 配置db的用户名
    props.setProperty(MultiStorageConfig.STORAGES + ".db.password", "pass"); // 配置db的密码
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.storage", "jdbc"); // 配置mysql存储类型
    props.setProperty(
        MultiStorageConfig.STORAGES + ".mysql.contact_points", "jdbc:mysql://localhost:3306/"); // 配置mysql连接字符串
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.username", "root"); // 配置mysql用户名
    props.setProperty(MultiStorageConfig.STORAGES + ".mysql.password", "mysql"); // 配置mysql密码

    props.setProperty(
        MultiStorageConfig.TABLE_MAPPING,
        "user.order:cassandra,user.customer:mysql,coordinator.state:cassandra"); // 配置表映射

    props.setProperty(
        MultiStorageConfig.NAMESPACE_MAPPING, "namespace1:cassandra,namespace2:mysql"); // 配置命名空间映射

    props.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "cassandra"); // 配置默认存储

    // Act Assert
    assertThatThrownBy(() -> new MultiStorageConfig(new DatabaseConfig(props))) // 验证创建MultiStorageConfig实例时抛出异常
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }
}