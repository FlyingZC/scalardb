package com.scalar.db.storage.jdbc;

/**
 * Test-only enum mainly used like `@EnumSource(RdbEngine.class)`. Branching by this enum leads to
 * low cohesion, so use {@link RdbEngineFactory} to create {@link RdbEngineStrategy} subclasses
 * instead. // 仅用于测试的枚举，主要用于@EnumSource(RdbEngine.class)参数化测试，通过此枚举进行分支判断会导致低内聚，应使用RdbEngineFactory创建RdbEngineStrategy子类来替代
 */
public enum RdbEngine { // 定义关系型数据库引擎类型的枚举，用于标识ScalarDB支持的各种关系型数据库
  MYSQL, // MySQL数据库引擎
  POSTGRESQL, // PostgreSQL数据库引擎
  ORACLE, // Oracle数据库引擎
  SQL_SERVER, // Microsoft SQL Server数据库引擎
  SQLITE, // SQLite数据库引擎
  YUGABYTE, // YugabyteDB数据库引擎
  MARIADB, // MariaDB数据库引擎
  DB2; // IBM DB2数据库引擎

  public static RdbEngineStrategy createRdbEngineStrategy(RdbEngine rdbEngine) { // 根据RdbEngine枚举值创建对应的RdbEngineStrategy策略实例，用于处理不同数据库引擎的特定行为
    switch (rdbEngine) { // 根据传入的数据库引擎类型进行分支判断
      case MYSQL: // 如果是MySQL数据库引擎
        return new RdbEngineMysql(); // 返回MySQL数据库引擎策略实例
      case POSTGRESQL: // 如果是PostgreSQL数据库引擎
        return new RdbEnginePostgresql(); // 返回PostgreSQL数据库引擎策略实例
      case ORACLE: // 如果是Oracle数据库引擎
        return new RdbEngineOracle(); // 返回Oracle数据库引擎策略实例
      case SQL_SERVER: // 如果是SQL Server数据库引擎
        return new RdbEngineSqlServer(); // 返回SQL Server数据库引擎策略实例
      case SQLITE: // 如果是SQLite数据库引擎
        return new RdbEngineSqlite(); // 返回SQLite数据库引擎策略实例
      case YUGABYTE: // 如果是YugabyteDB数据库引擎
        return new RdbEngineYugabyte(); // 返回YugabyteDB数据库引擎策略实例
      case MARIADB: // 如果是MariaDB数据库引擎
        return new RdbEngineMariaDB(); // 返回MariaDB数据库引擎策略实例
      case DB2: // 如果是DB2数据库引擎
        return new RdbEngineDb2(); // 返回DB2数据库引擎策略实例
      default: // 如果遇到不支持的数据库引擎类型
        throw new AssertionError("Unsupported rdbEngine " + rdbEngine); // 抛出断言错误，表示不支持该数据库引擎
    } // switch语句结束
  } // createRdbEngineStrategy方法结束
} // RdbEngine枚举类结束
