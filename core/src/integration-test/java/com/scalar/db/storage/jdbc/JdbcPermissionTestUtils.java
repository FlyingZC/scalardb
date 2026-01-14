package com.scalar.db.storage.jdbc; // JDBC存储模块的包声明，包含JDBC相关的数据库操作实现

import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB数据库配置类，用于读取和管理数据库连接配置
import com.scalar.db.util.PermissionTestUtils; // 导入权限测试工具接口，定义了用户管理相关操作的规范
import java.sql.Connection; // 导入JDBC连接类，用于建立与数据库的连接
import java.sql.SQLException; // 导入SQL异常类，用于处理数据库操作过程中的错误
import java.sql.Statement; // 导入JDBC语句类，用于执行SQL语句
import java.util.Properties; // 导入Java属性类，用于存储键值对形式的配置信息
import org.apache.commons.dbcp2.BasicDataSource; // 导入Apache Commons DBCP2数据源类，提供数据库连接池功能

public class JdbcPermissionTestUtils implements PermissionTestUtils { // JDBC权限测试工具类，实现了PermissionTestUtils接口，用于管理不同关系型数据库的用户和权限，支持MySQL、Oracle、PostgreSQL、SQL Server、DB2等多种数据库引擎
  public static final int DDL_WAIT_SECONDS = 1; // DDL操作等待时间常量（秒），用于在执行数据定义语言操作后等待，确保数据库元数据变更生效
  private final RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，封装了不同数据库（MySQL、Oracle、PostgreSQL等）的特定行为和SQL语法差异
  private final BasicDataSource dataSource; // 数据库连接池对象，使用Apache Commons DBCP2实现，用于高效管理和复用数据库连接

  public JdbcPermissionTestUtils(Properties properties) { // 构造函数，接收数据库配置属性对象，初始化JDBC权限测试工具
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 将Properties对象转换为DatabaseConfig，再封装为JdbcConfig，用于解析JDBC特定的配置参数
    rdbEngine = RdbEngineFactory.create(config); // 根据JdbcConfig创建对应的数据库引擎策略对象，工厂模式根据配置自动识别数据库类型
    dataSource = JdbcUtils.initDataSourceForAdmin(config, rdbEngine); // 使用JdbcUtils初始化管理员权限的数据源连接池，用于执行需要管理员权限的操作（如创建用户、授予权限）
  }

  @Override
  public void createNormalUser(String userName, String password) { // 创建普通用户的方法，接收用户名和密码参数，根据不同的数据库引擎执行相应的创建用户SQL语句
    if (!JdbcTestUtils.isDb2(rdbEngine)) { // 检查当前数据库是否为DB2，DB2数据库使用特殊的用户管理机制，不需要在此处创建用户
      try (Connection connection = dataSource.getConnection()) { // 使用try-with-resources语法自动管理连接，从连接池获取数据库连接
        String createUserSql = getCreateUserSql(userName, password); // 根据数据库引擎类型生成对应的创建用户SQL语句
        try (Statement statement = connection.createStatement()) { // 创建JDBC Statement对象，用于执行SQL语句
          statement.execute(createUserSql); // 执行创建用户的SQL语句，在数据库中创建新用户
        }
      } catch (SQLException e) { // 捕获SQL异常，处理数据库操作过程中可能出现的错误
        throw new RuntimeException("Failed to create user: " + userName, e); // 将SQL异常包装为运行时异常抛出，包含用户名信息便于调试
      }
    }
  }

  @Override
  public void dropNormalUser(String userName) { // 删除普通用户的方法，接收用户名参数，根据不同的数据库引擎执行相应的删除用户SQL语句
    if (!JdbcTestUtils.isDb2(rdbEngine)) { // 检查当前数据库是否为DB2，DB2数据库使用特殊的用户管理机制，不需要在此处删除用户
      try (Connection connection = dataSource.getConnection()) { // 使用try-with-resources语法自动管理连接，从连接池获取数据库连接
        String dropUserSql = getDropUserSql(userName); // 根据数据库引擎类型生成对应的删除用户SQL语句
        try (Statement statement = connection.createStatement()) { // 创建JDBC Statement对象，用于执行SQL语句
          statement.execute(dropUserSql); // 执行删除用户的SQL语句，从数据库中移除指定用户
        }
      } catch (SQLException e) { // 捕获SQL异常，处理数据库操作过程中可能出现的错误
        throw new RuntimeException("Failed to drop user: " + userName, e); // 将SQL异常包装为运行时异常抛出，包含用户名信息便于调试
      }
    }
  }

  @Override
  public void grantRequiredPermission(String userName) { // 为用户授予所需权限的方法，接收用户名参数，根据不同的数据库引擎授予执行ScalarDB操作所需的权限
    try (Connection connection = dataSource.getConnection()) { // 使用try-with-resources语法自动管理连接，从连接池获取数据库连接
      String[] grantStatements = getGrantPermissionStatements(userName); // 获取需要执行的所有授权SQL语句数组，不同数据库需要授予不同的权限组合
      try (Statement statement = connection.createStatement()) { // 创建JDBC Statement对象，用于执行SQL语句
        for (String sql : grantStatements) { // 遍历所有授权SQL语句
          statement.execute(sql); // 依次执行每条授权SQL语句，为用户授予相应的数据库权限
        }
      }
    } catch (SQLException e) { // 捕获SQL异常，处理数据库操作过程中可能出现的错误
      throw new RuntimeException("Failed to grant permissions to user: " + userName, e); // 将SQL异常包装为运行时异常抛出，包含用户名信息便于调试
    }
  }

  private String getCreateUserSql(String userName, String password) { // 生成创建用户的SQL语句，根据不同的数据库引擎返回相应语法的SQL
    if (JdbcTestUtils.isMysql(rdbEngine)) { // 判断当前数据库是否为MySQL
      return String.format("CREATE USER '%s'@'%%' IDENTIFIED BY '%s'", userName, password); // 返回MySQL语法的创建用户SQL，用户名需要用单引号包裹，允许从任何主机（%）连接
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库是否为Oracle
      return String.format("CREATE USER %s IDENTIFIED BY %s", userName, password); // 返回Oracle语法的创建用户SQL，用户名和密码不需要单引号
    } else if (JdbcTestUtils.isPostgresql(rdbEngine)) { // 判断当前数据库是否为PostgreSQL
      return String.format("CREATE USER %s WITH PASSWORD '%s'", userName, password); // 返回PostgreSQL语法的创建用户SQL，使用WITH PASSWORD子句
    } else if (JdbcTestUtils.isSqlite(rdbEngine)) { // 判断当前数据库是否为SQLite
      throw new UnsupportedOperationException("SQLite does not support user management"); // SQLite不支持用户管理，抛出不支持操作异常
    } else if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 判断当前数据库是否为SQL Server
      return String.format( // 返回SQL Server语法的创建用户SQL，需要先创建LOGIN（服务器级别登录），再创建USER（数据库级别用户）
          "CREATE LOGIN %s WITH PASSWORD = '%s', DEFAULT_DATABASE = master , CHECK_POLICY = OFF, CHECK_EXPIRATION = OFF; CREATE USER %s FOR LOGIN %s",
          userName, password, userName, userName); // CHECK_POLICY和CHECK_EXPIRATION设置为OFF，禁用密码策略和过期检查
    } else { // 其他不支持的数据库类型
      throw new UnsupportedOperationException("Creating users is not supported for " + rdbEngine); // 抛出不支持操作异常，提示当前数据库不支持创建用户
    }
  }

  private String getDropUserSql(String userName) { // 生成删除用户的SQL语句，根据不同的数据库引擎返回相应语法的SQL
    if (JdbcTestUtils.isMysql(rdbEngine)) { // 判断当前数据库是否为MySQL
      return String.format("DROP USER '%s'@'%%'", userName); // 返回MySQL语法的删除用户SQL，需要指定主机名（%表示任意主机）
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库是否为Oracle
      return String.format("DROP USER %s", userName); // 返回Oracle语法的删除用户SQL
    } else if (JdbcTestUtils.isPostgresql(rdbEngine)) { // 判断当前数据库是否为PostgreSQL
      return String.format("DROP USER %s", userName); // 返回PostgreSQL语法的删除用户SQL
    } else if (JdbcTestUtils.isSqlite(rdbEngine)) { // 判断当前数据库是否为SQLite
      throw new UnsupportedOperationException("SQLite does not support user management"); // SQLite不支持用户管理，抛出不支持操作异常
    } else if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 判断当前数据库是否为SQL Server
      return String.format("DROP USER %s; DROP LOGIN %s", userName, userName); // 返回SQL Server语法的删除用户SQL，需要同时删除数据库用户和服务器登录
    } else { // 其他不支持的数据库类型
      throw new UnsupportedOperationException("Dropping users is not supported for " + rdbEngine); // 抛出不支持操作异常，提示当前数据库不支持删除用户
    }
  }

  private String[] getGrantPermissionStatements(String userName) { // 获取授权SQL语句数组，根据不同的数据库引擎返回相应的权限授予语句
    if (JdbcTestUtils.isMysql(rdbEngine)) { // 判断当前数据库是否为MySQL
      return new String[] { // 返回MySQL的授权SQL语句数组，授予ScalarDB操作所需的所有权限
        String.format("GRANT CREATE ON *.* TO '%s'@'%%'", userName), // 授予创建权限，允许用户创建数据库和表（*.*表示所有数据库的所有表）
        String.format("GRANT DROP ON *.* TO '%s'@'%%'", userName), // 授予删除权限，允许用户删除数据库和表
        String.format("GRANT INDEX ON *.* TO '%s'@'%%'", userName), // 授予索引权限，允许用户创建和删除索引
        String.format("GRANT ALTER ON *.* TO '%s'@'%%'", userName), // 授予修改权限，允许用户修改表结构
        String.format("GRANT SELECT ON *.* TO '%s'@'%%'", userName), // 授予查询权限，允许用户读取数据
        String.format("GRANT INSERT ON *.* TO '%s'@'%%'", userName), // 授予插入权限，允许用户插入数据
        String.format("GRANT UPDATE ON *.* TO '%s'@'%%'", userName), // 授予更新权限，允许用户修改数据
        String.format("GRANT DELETE ON *.* TO '%s'@'%%'", userName) // 授予删除权限，允许用户删除数据
      };
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库是否为Oracle
      return new String[] { // 返回Oracle的授权SQL语句数组，Oracle需要授予更细粒度的系统权限
        String.format("GRANT CREATE SESSION TO %s", userName), // 授予创建会话权限，允许用户连接到数据库
        String.format("GRANT CREATE USER TO %s", userName), // 授予创建用户权限，允许用户创建其他用户
        String.format("GRANT DROP USER TO %s", userName), // 授予删除用户权限，允许用户删除其他用户
        String.format("GRANT ALTER USER TO %s", userName), // 授予修改用户权限，允许用户修改其他用户的属性
        String.format("GRANT CREATE ANY TABLE TO %s", userName), // 授予创建任意表的权限，允许用户在任何schema中创建表
        String.format("GRANT DROP ANY TABLE TO %s", userName), // 授予删除任意表的权限，允许用户删除任何schema中的表
        String.format("GRANT CREATE ANY INDEX TO %s", userName), // 授予创建任意索引的权限，允许用户在任何表上创建索引
        String.format("GRANT DROP ANY INDEX TO %s", userName), // 授予删除任意索引的权限，允许用户删除任何索引
        String.format("GRANT ALTER ANY TABLE TO %s", userName), // 授予修改任意表的权限，允许用户修改任何表的结构
        String.format("GRANT SELECT ANY TABLE TO %s", userName), // 授予查询任意表的权限，允许用户读取任何表的数据
        String.format("GRANT INSERT ANY TABLE TO %s", userName), // 授予插入任意表的权限，允许用户向任何表插入数据
        String.format("GRANT UPDATE ANY TABLE TO %s", userName), // 授予更新任意表的权限，允许用户修改任何表的数据
        String.format("GRANT DELETE ANY TABLE TO %s", userName) // 授予删除任意表的权限，允许用户删除任何表的数据
      };
    } else if (JdbcTestUtils.isPostgresql(rdbEngine)) { // 判断当前数据库是否为PostgreSQL
      return new String[] {String.format("ALTER ROLE %s SUPERUSER;", userName)}; // 返回PostgreSQL的授权SQL，直接授予超级用户权限，拥有所有数据库操作权限
    } else if (JdbcTestUtils.isSqlite(rdbEngine)) { // 判断当前数据库是否为SQLite
      throw new UnsupportedOperationException("SQLite does not support authorization mechanism"); // SQLite不支持授权机制，抛出不支持操作异常
    } else if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 判断当前数据库是否为SQL Server
      return new String[] { // 返回SQL Server的授权SQL语句数组，通过将用户添加到固定数据库角色来授予权限
        String.format("ALTER ROLE [db_ddladmin] ADD MEMBER %s", userName), // 将用户添加到db_ddladmin角色，授予数据定义语言权限（创建、修改、删除数据库对象）
        String.format("ALTER ROLE [db_datareader] ADD MEMBER %s", userName), // 将用户添加到db_datareader角色，授予读取所有数据的权限
        String.format("ALTER ROLE [db_datawriter] ADD MEMBER %s", userName) // 将用户添加到db_datawriter角色，授予插入、更新、删除数据的权限
      };
    } else if (JdbcTestUtils.isDb2(rdbEngine)) { // 判断当前数据库是否为DB2
      return new String[] { // 返回DB2的授权SQL语句数组
        String.format("GRANT DBADM ON DATABASE TO USER %s", userName), // 授予数据库管理员权限，允许用户执行所有数据库管理操作
        String.format("GRANT DATAACCESS ON DATABASE TO USER %s", userName) // 授予数据访问权限，允许用户访问数据库中的所有数据
      };
    } else { // 其他不支持的数据库类型
      throw new UnsupportedOperationException( // 抛出不支持操作异常
          "Granting permissions is not supported for " + rdbEngine); // 提示当前数据库不支持授权操作
    }
  }

  @Override
  public void close() { // 关闭资源的方法，释放数据库连接池等资源
    try { // 尝试关闭数据源
      dataSource.close(); // 关闭BasicDataSource连接池，释放所有数据库连接和相关资源
    } catch (Exception e) { // 捕获关闭过程中可能出现的异常
      throw new RuntimeException("Failed to close the data source", e); // 将异常包装为运行时异常抛出，提示数据源关闭失败
    }
  }
}
