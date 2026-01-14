package com.scalar.db.storage.jdbc;

import static com.scalar.db.config.ConfigUtils.getBoolean;
import static com.scalar.db.config.ConfigUtils.getInt;
import static com.scalar.db.config.ConfigUtils.getString;

import com.scalar.db.common.CoreError;
import com.scalar.db.config.DatabaseConfig;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
import javax.annotation.concurrent.Immutable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Immutable // 标记此类为不可变类，线程安全，实例创建后状态不可修改
public class JdbcConfig { // JDBC存储配置类，负责解析和管理JDBC相关的所有配置参数，包括连接池、隔离级别、各数据库特定配置等
  private static final Logger logger = LoggerFactory.getLogger(JdbcConfig.class); // 日志记录器，用于输出配置相关的警告和错误信息

  public static final String STORAGE_NAME = "jdbc"; // 存储名称常量，标识使用JDBC存储实现
  public static final String TRANSACTION_MANAGER_NAME = STORAGE_NAME; // 事务管理器名称常量，与存储名称相同，标识使用JDBC事务管理器
  public static final String PREFIX = DatabaseConfig.PREFIX + STORAGE_NAME + "."; // 配置属性前缀，所有JDBC相关配置都以"scalar.jdbc."开头
  public static final String CONNECTION_POOL_MIN_IDLE = PREFIX + "connection_pool.min_idle"; // 主连接池最小空闲连接数配置项键名
  public static final String CONNECTION_POOL_MAX_IDLE = PREFIX + "connection_pool.max_idle"; // 主连接池最大空闲连接数配置项键名
  public static final String CONNECTION_POOL_MAX_TOTAL = PREFIX + "connection_pool.max_total"; // 主连接池最大总连接数配置项键名
  public static final String PREPARED_STATEMENTS_POOL_ENABLED = // 预编译语句池是否启用的配置项键名
      PREFIX + "prepared_statements_pool.enabled";
  public static final String PREPARED_STATEMENTS_POOL_MAX_OPEN = // 预编译语句池最大打开语句数的配置项键名
      PREFIX + "prepared_statements_pool.max_open";

  public static final String ISOLATION_LEVEL = PREFIX + "isolation_level"; // 事务隔离级别配置项键名

  /** @deprecated As of 5.0, will be removed. */ // 标记该配置项已废弃，5.0版本将移除
  @Deprecated public static final String TABLE_METADATA_SCHEMA = PREFIX + "table_metadata.schema"; // 表元数据Schema配置项键名（已废弃）

  public static final String TABLE_METADATA_CONNECTION_POOL_MIN_IDLE = // 表元数据连接池最小空闲连接数配置项键名
      PREFIX + "table_metadata.connection_pool.min_idle";
  public static final String TABLE_METADATA_CONNECTION_POOL_MAX_IDLE = // 表元数据连接池最大空闲连接数配置项键名
      PREFIX + "table_metadata.connection_pool.max_idle";
  public static final String TABLE_METADATA_CONNECTION_POOL_MAX_TOTAL = // 表元数据连接池最大总连接数配置项键名
      PREFIX + "table_metadata.connection_pool.max_total";

  public static final String ADMIN_CONNECTION_POOL_MIN_IDLE = // 管理操作连接池最小空闲连接数配置项键名
      PREFIX + "admin.connection_pool.min_idle";
  public static final String ADMIN_CONNECTION_POOL_MAX_IDLE = // 管理操作连接池最大空闲连接数配置项键名
      PREFIX + "admin.connection_pool.max_idle";
  public static final String ADMIN_CONNECTION_POOL_MAX_TOTAL = // 管理操作连接池最大总连接数配置项键名
      PREFIX + "admin.connection_pool.max_total";

  public static final String MYSQL_VARIABLE_KEY_COLUMN_SIZE = // MySQL可变长度键列大小配置项键名
      PREFIX + "mysql.variable_key_column_size";
  public static final String ORACLE_VARIABLE_KEY_COLUMN_SIZE = // Oracle可变长度键列大小配置项键名
      PREFIX + "oracle.variable_key_column_size";
  public static final String DB2_VARIABLE_KEY_COLUMN_SIZE = PREFIX + "db2.variable_key_column_size"; // DB2可变长度键列大小配置项键名
  public static final String ORACLE_TIME_COLUMN_DEFAULT_DATE_COMPONENT = // Oracle时间列默认日期组件配置项键名
      PREFIX + "oracle.time_column.default_date_component";
  public static final String DB2_TIME_COLUMN_DEFAULT_DATE_COMPONENT = // DB2时间列默认日期组件配置项键名
      PREFIX + "db2.time_column.default_date_component";
  public static final int DEFAULT_CONNECTION_POOL_MIN_IDLE = 20; // 主连接池默认最小空闲连接数为20
  public static final int DEFAULT_CONNECTION_POOL_MAX_IDLE = 50; // 主连接池默认最大空闲连接数为50
  public static final int DEFAULT_CONNECTION_POOL_MAX_TOTAL = 200; // 主连接池默认最大总连接数为200
  public static final boolean DEFAULT_PREPARED_STATEMENTS_POOL_ENABLED = false; // 预编译语句池默认不启用
  public static final int DEFAULT_PREPARED_STATEMENTS_POOL_MAX_OPEN = -1; // 预编译语句池默认最大打开语句数为-1（无限制）

  public static final int DEFAULT_TABLE_METADATA_CONNECTION_POOL_MIN_IDLE = 5; // 表元数据连接池默认最小空闲连接数为5
  public static final int DEFAULT_TABLE_METADATA_CONNECTION_POOL_MAX_IDLE = 10; // 表元数据连接池默认最大空闲连接数为10
  public static final int DEFAULT_TABLE_METADATA_CONNECTION_POOL_MAX_TOTAL = 25; // 表元数据连接池默认最大总连接数为25

  public static final int DEFAULT_ADMIN_CONNECTION_POOL_MIN_IDLE = 5; // 管理操作连接池默认最小空闲连接数为5
  public static final int DEFAULT_ADMIN_CONNECTION_POOL_MAX_IDLE = 10; // 管理操作连接池默认最大空闲连接数为10
  public static final int DEFAULT_ADMIN_CONNECTION_POOL_MAX_TOTAL = 25; // 管理操作连接池默认最大总连接数为25

  // MySQL, Oracle and Db2 have limitations regarding the total size of key columns. Thus, we should
  // set a small but enough key column size so that users can create multiple key columns without
  // exceeding the limit and changing the default. Since we found the old default size of 64 bytes
  // was small for some applications, we changed it based on the following specifications. See the
  // official documents for details.
  // 1) In MySQL, the maximum total size of key columns is 3072 bytes in the default, and thus,
  // depending on the charset, it can be up to 768 characters long. It can further be reduced if the
  // different settings are used.
  // 2) In Oracle, the maximum total size of key columns is approximately 75% of the database block
  // size minus some overhead. The default block size is 8KB, and it is typically 4kB or 8kB. Thus,
  // the maximum size can be similar to MySQL.
  // 3) In Db2, the maximum total size of key columns is indexPageSize/4, since the default page
  // size is 4KB, the default key column size is 1024 bytes. So the maximum size can be similar to
  // MySQL.
  //
  // See the official documents for details.
  // https://dev.mysql.com/doc/refman/8.0/en/innodb-limits.html
  // https://docs.oracle.com/en/database/oracle/oracle-database/23/refrn/logical-database-limits.html
  // https://www.ibm.com/docs/en/db2/12.1.0?topic=sql-xml-limits
  // MySQL、Oracle和Db2对键列的总大小有限制，因此需要设置一个足够小但又能满足需求的键列大小，以便用户可以创建多个键列而不会超过限制
  // 1) MySQL中，键列的最大总大小默认为3072字节，根据字符集不同，最多可达768个字符长度
  // 2) Oracle中，键列的最大总大小约为数据库块大小的75%减去一些开销，默认块大小为8KB
  // 3) Db2中，键列的最大总大小为indexPageSize/4，默认页大小为4KB，因此默认键列大小为1024字节
  public static final int DEFAULT_VARIABLE_KEY_COLUMN_SIZE = 128; // 可变长度键列默认大小为128字节，平衡了各数据库的键列大小限制
  // As the partition key `tx_id` of the coordinator state table, we need a UUID string plus a
  // 25-byte prefix for the group commit feature; thus, we set 64 bytes as the minimum.
  // 作为协调器状态表的分区键`tx_id`，需要一个UUID字符串加上25字节的前缀用于组提交功能，因此将64字节设为最小值
  public static final int MINIMUM_VARIABLE_KEY_COLUMN_SIZE = 64; // 可变长度键列的最小大小为64字节，确保能容纳UUID和组提交前缀

  // In Oracle, there is no data type to only store a time component without a date. So ScalarDB
  // stores every value of the TIME type with the same date component columns for ease of
  // comparison and sorting. The default date component is 1970-01-01.
  // Oracle中，没有仅存储时间组件而不包含日期的数据类型，因此ScalarDB将所有TIME类型的值与相同的日期组件列一起存储，以便于比较和排序
  public static final String DEFAULT_ORACLE_TIME_COLUMN_DEFAULT_DATE_COMPONENT = "1970-01-01"; // Oracle时间列默认日期组件为1970-01-01

  // In Db2, to store a date with a fractional second, the timestamp type is used since Db2 TIME
  // type does not provide fractional seconds. So ScalarDB stores every value of the TIME type with
  // the same date component columns for ease of comparison and sorting. The default date component
  // is 1970-01-01.
  // 在Db2中，要存储带小数秒的日期，使用timestamp类型，因为Db2 TIME类型不提供小数秒，因此ScalarDB将所有TIME类型的值与相同的日期组件列一起存储
  public static final String DEFAULT_DB2_TIME_COLUMN_DEFAULT_DATE_COMPONENT = "1970-01-01"; // DB2时间列默认日期组件为1970-01-01

  private final DatabaseConfig databaseConfig; // 底层数据库配置对象，包含所有ScalarDB的配置属性

  private final String jdbcUrl; // JDBC连接URL，用于连接到数据库
  @Nullable private final String username; // 数据库用户名，可为空表示使用默认认证
  @Nullable private final String password; // 数据库密码，可为空表示使用默认认证

  private final int connectionPoolMinIdle; // 主连接池最小空闲连接数
  private final int connectionPoolMaxIdle; // 主连接池最大空闲连接数
  private final int connectionPoolMaxTotal; // 主连接池最大总连接数
  private final boolean preparedStatementsPoolEnabled; // 是否启用预编译语句池
  private final int preparedStatementsPoolMaxOpen; // 预编译语句池最大打开语句数

  @Nullable private final Isolation isolation; // 事务隔离级别，可为空表示使用数据库默认隔离级别

  private final String metadataSchema; // 元数据Schema名称，用于存储表元数据
  private final int tableMetadataConnectionPoolMinIdle; // 表元数据连接池最小空闲连接数
  private final int tableMetadataConnectionPoolMaxIdle; // 表元数据连接池最大空闲连接数
  private final int tableMetadataConnectionPoolMaxTotal; // 表元数据连接池最大总连接数

  private final int adminConnectionPoolMinIdle; // 管理操作连接池最小空闲连接数
  private final int adminConnectionPoolMaxIdle; // 管理操作连接池最大空闲连接数
  private final int adminConnectionPoolMaxTotal; // 管理操作连接池最大总连接数

  private final int mysqlVariableKeyColumnSize; // MySQL可变长度键列大小
  private final int oracleVariableKeyColumnSize; // Oracle可变长度键列大小
  private final int db2VariableKeyColumnSize; // DB2可变长度键列大小

  private final LocalDate oracleTimeColumnDefaultDateComponent; // Oracle时间列默认日期组件，用于存储TIME类型数据
  private final LocalDate db2TimeColumnDefaultDateComponent; // DB2时间列默认日期组件，用于存储TIME类型数据

  public JdbcConfig(DatabaseConfig databaseConfig) { // 构造函数，根据DatabaseConfig对象初始化所有JDBC配置参数
    this.databaseConfig = databaseConfig; // 保存底层数据库配置对象引用
    String storage = databaseConfig.getStorage(); // 获取存储类型配置
    String transactionManager = databaseConfig.getTransactionManager(); // 获取事务管理器类型配置
    if (!storage.equals(STORAGE_NAME) && !transactionManager.equals(TRANSACTION_MANAGER_NAME)) { // 验证存储类型或事务管理器类型是否为jdbc
      throw new IllegalArgumentException( // 如果都不是jdbc，抛出非法参数异常
          DatabaseConfig.STORAGE
              + " or "
              + DatabaseConfig.TRANSACTION_MANAGER
              + " should be '"
              + STORAGE_NAME
              + "'");
    }

    if (databaseConfig.getContactPoints().isEmpty()) { // 检查联系点（JDBC URL）是否为空
      throw new IllegalArgumentException(CoreError.INVALID_CONTACT_POINTS.buildMessage()); // 如果为空，抛出非法参数异常
    }
    jdbcUrl = databaseConfig.getContactPoints().get(0); // 从联系点列表中获取第一个作为JDBC URL
    username = databaseConfig.getUsername().orElse(null); // 获取用户名，不存在则返回null
    password = databaseConfig.getPassword().orElse(null); // 获取密码，不存在则返回null

    connectionPoolMinIdle = // 从配置中获取主连接池最小空闲连接数，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            CONNECTION_POOL_MIN_IDLE,
            DEFAULT_CONNECTION_POOL_MIN_IDLE);
    connectionPoolMaxIdle = // 从配置中获取主连接池最大空闲连接数，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            CONNECTION_POOL_MAX_IDLE,
            DEFAULT_CONNECTION_POOL_MAX_IDLE);
    connectionPoolMaxTotal = // 从配置中获取主连接池最大总连接数，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            CONNECTION_POOL_MAX_TOTAL,
            DEFAULT_CONNECTION_POOL_MAX_TOTAL);
    preparedStatementsPoolEnabled = // 从配置中获取是否启用预编译语句池，未配置则使用默认值
        getBoolean(
            databaseConfig.getProperties(),
            PREPARED_STATEMENTS_POOL_ENABLED,
            DEFAULT_PREPARED_STATEMENTS_POOL_ENABLED);
    preparedStatementsPoolMaxOpen = // 从配置中获取预编译语句池最大打开语句数，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            PREPARED_STATEMENTS_POOL_MAX_OPEN,
            DEFAULT_PREPARED_STATEMENTS_POOL_MAX_OPEN);

    String isolationLevel = getString(databaseConfig.getProperties(), ISOLATION_LEVEL, null); // 从配置中获取事务隔离级别字符串
    if (isolationLevel != null) { // 如果配置了隔离级别
      isolation = Isolation.valueOf(isolationLevel.toUpperCase(Locale.ROOT)); // 将字符串转换为大写并解析为Isolation枚举
    } else { // 如果未配置隔离级别
      isolation = null; // 设置为null，表示使用数据库默认隔离级别
    }

    tableMetadataConnectionPoolMinIdle = // 从配置中获取表元数据连接池最小空闲连接数，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            TABLE_METADATA_CONNECTION_POOL_MIN_IDLE,
            DEFAULT_TABLE_METADATA_CONNECTION_POOL_MIN_IDLE);
    tableMetadataConnectionPoolMaxIdle = // 从配置中获取表元数据连接池最大空闲连接数，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            TABLE_METADATA_CONNECTION_POOL_MAX_IDLE,
            DEFAULT_TABLE_METADATA_CONNECTION_POOL_MAX_IDLE);
    tableMetadataConnectionPoolMaxTotal = // 从配置中获取表元数据连接池最大总连接数，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            TABLE_METADATA_CONNECTION_POOL_MAX_TOTAL,
            DEFAULT_TABLE_METADATA_CONNECTION_POOL_MAX_TOTAL);

    adminConnectionPoolMinIdle = // 从配置中获取管理操作连接池最小空闲连接数，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            ADMIN_CONNECTION_POOL_MIN_IDLE,
            DEFAULT_ADMIN_CONNECTION_POOL_MIN_IDLE);
    adminConnectionPoolMaxIdle = // 从配置中获取管理操作连接池最大空闲连接数，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            ADMIN_CONNECTION_POOL_MAX_IDLE,
            DEFAULT_ADMIN_CONNECTION_POOL_MAX_IDLE);
    adminConnectionPoolMaxTotal = // 从配置中获取管理操作连接池最大总连接数，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            ADMIN_CONNECTION_POOL_MAX_TOTAL,
            DEFAULT_ADMIN_CONNECTION_POOL_MAX_TOTAL);

    mysqlVariableKeyColumnSize = // 从配置中获取MySQL可变长度键列大小，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            MYSQL_VARIABLE_KEY_COLUMN_SIZE,
            DEFAULT_VARIABLE_KEY_COLUMN_SIZE);

    oracleVariableKeyColumnSize = // 从配置中获取Oracle可变长度键列大小，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            ORACLE_VARIABLE_KEY_COLUMN_SIZE,
            DEFAULT_VARIABLE_KEY_COLUMN_SIZE);

    db2VariableKeyColumnSize = // 从配置中获取DB2可变长度键列大小，未配置则使用默认值
        getInt(
            databaseConfig.getProperties(),
            DB2_VARIABLE_KEY_COLUMN_SIZE,
            DEFAULT_VARIABLE_KEY_COLUMN_SIZE);

    if (mysqlVariableKeyColumnSize < MINIMUM_VARIABLE_KEY_COLUMN_SIZE // 验证MySQL可变长度键列大小是否小于最小值
        || oracleVariableKeyColumnSize < MINIMUM_VARIABLE_KEY_COLUMN_SIZE // 验证Oracle可变长度键列大小是否小于最小值
        || db2VariableKeyColumnSize < MINIMUM_VARIABLE_KEY_COLUMN_SIZE) { // 验证DB2可变长度键列大小是否小于最小值
      throw new IllegalArgumentException(CoreError.INVALID_VARIABLE_KEY_COLUMN_SIZE.buildMessage()); // 如果任一数据库的键列大小小于最小值，抛出非法参数异常
    }

    String oracleTimeColumnDefaultDateComponentString = // 从配置中获取Oracle时间列默认日期组件字符串，未配置则使用默认值
        getString(
            databaseConfig.getProperties(),
            ORACLE_TIME_COLUMN_DEFAULT_DATE_COMPONENT,
            DEFAULT_ORACLE_TIME_COLUMN_DEFAULT_DATE_COMPONENT);
    assert oracleTimeColumnDefaultDateComponentString != null; // 断言Oracle时间列默认日期组件字符串不为null
    oracleTimeColumnDefaultDateComponent = // 将日期字符串解析为LocalDate对象
        LocalDate.parse(
            oracleTimeColumnDefaultDateComponentString, DateTimeFormatter.ISO_LOCAL_DATE);
    String db2TimeColumnDefaultDateComponentString = // 从配置中获取DB2时间列默认日期组件字符串，未配置则使用默认值
        getString(
            databaseConfig.getProperties(),
            DB2_TIME_COLUMN_DEFAULT_DATE_COMPONENT,
            DEFAULT_DB2_TIME_COLUMN_DEFAULT_DATE_COMPONENT);
    assert db2TimeColumnDefaultDateComponentString != null; // 断言DB2时间列默认日期组件字符串不为null
    db2TimeColumnDefaultDateComponent = // 将日期字符串解析为LocalDate对象
        LocalDate.parse(db2TimeColumnDefaultDateComponentString, DateTimeFormatter.ISO_LOCAL_DATE);

    if (databaseConfig.getProperties().containsKey(TABLE_METADATA_SCHEMA)) { // 检查是否配置了已废弃的TABLE_METADATA_SCHEMA属性
      logger.warn( // 输出警告日志，提示该配置项已废弃
          "The configuration property \""
              + TABLE_METADATA_SCHEMA
              + "\" is deprecated and will be removed in 5.0.0.");

      metadataSchema = // 从配置中获取元数据Schema名称，未配置则使用系统命名空间名称
          getString(
              databaseConfig.getProperties(),
              TABLE_METADATA_SCHEMA,
              DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME);
    } else { // 如果未配置已废弃的TABLE_METADATA_SCHEMA属性
      metadataSchema = databaseConfig.getSystemNamespaceName(); // 使用系统命名空间名称作为元数据Schema名称
    }
  }

  public DatabaseConfig getDatabaseConfig() { // 获取底层数据库配置对象
    return databaseConfig; // 返回DatabaseConfig对象
  }

  public String getJdbcUrl() { // 获取JDBC连接URL
    return jdbcUrl; // 返回JDBC URL字符串
  }

  public Optional<String> getUsername() { // 获取数据库用户名
    return Optional.ofNullable(username); // 返回Optional包装的用户名，可能为空
  }

  public Optional<String> getPassword() { // 获取数据库密码
    return Optional.ofNullable(password); // 返回Optional包装的密码，可能为空
  }

  public int getConnectionPoolMinIdle() { // 获取主连接池最小空闲连接数
    return connectionPoolMinIdle; // 返回最小空闲连接数
  }

  public int getConnectionPoolMaxIdle() { // 获取主连接池最大空闲连接数
    return connectionPoolMaxIdle; // 返回最大空闲连接数
  }

  public int getConnectionPoolMaxTotal() { // 获取主连接池最大总连接数
    return connectionPoolMaxTotal; // 返回最大总连接数
  }

  public boolean isPreparedStatementsPoolEnabled() { // 判断是否启用预编译语句池
    return preparedStatementsPoolEnabled; // 返回是否启用的布尔值
  }

  public int getPreparedStatementsPoolMaxOpen() { // 获取预编译语句池最大打开语句数
    return preparedStatementsPoolMaxOpen; // 返回最大打开语句数
  }

  public Optional<Isolation> getIsolation() { // 获取事务隔离级别
    return Optional.ofNullable(isolation); // 返回Optional包装的隔离级别，可能为空
  }

  public String getMetadataSchema() { // 获取元数据Schema名称
    return metadataSchema; // 返回Schema名称字符串
  }

  public int getTableMetadataConnectionPoolMinIdle() { // 获取表元数据连接池最小空闲连接数
    return tableMetadataConnectionPoolMinIdle; // 返回最小空闲连接数
  }

  public int getTableMetadataConnectionPoolMaxIdle() { // 获取表元数据连接池最大空闲连接数
    return tableMetadataConnectionPoolMaxIdle; // 返回最大空闲连接数
  }

  public int getTableMetadataConnectionPoolMaxTotal() { // 获取表元数据连接池最大总连接数
    return tableMetadataConnectionPoolMaxTotal; // 返回最大总连接数
  }

  public int getAdminConnectionPoolMinIdle() { // 获取管理操作连接池最小空闲连接数
    return adminConnectionPoolMinIdle; // 返回最小空闲连接数
  }

  public int getAdminConnectionPoolMaxIdle() { // 获取管理操作连接池最大空闲连接数
    return adminConnectionPoolMaxIdle; // 返回最大空闲连接数
  }

  public int getAdminConnectionPoolMaxTotal() { // 获取管理操作连接池最大总连接数
    return adminConnectionPoolMaxTotal; // 返回最大总连接数
  }

  public int getMysqlVariableKeyColumnSize() { // 获取MySQL可变长度键列大小
    return mysqlVariableKeyColumnSize; // 返回键列大小字节数
  }

  public int getOracleVariableKeyColumnSize() { // 获取Oracle可变长度键列大小
    return oracleVariableKeyColumnSize; // 返回键列大小字节数
  }

  public int getDb2VariableKeyColumnSize() { // 获取DB2可变长度键列大小
    return db2VariableKeyColumnSize; // 返回键列大小字节数
  }

  public LocalDate getOracleTimeColumnDefaultDateComponent() { // 获取Oracle时间列默认日期组件
    return oracleTimeColumnDefaultDateComponent; // 返回LocalDate对象
  }

  public LocalDate getDb2TimeColumnDefaultDateComponent() { // 获取DB2时间列默认日期组件
    return db2TimeColumnDefaultDateComponent; // 返回LocalDate对象
  }
}