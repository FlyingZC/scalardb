package com.scalar.db.storage.jdbc;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.AssertionsForClassTypes.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RdbEngineSqliteTest { // SQLite数据库引擎测试类，用于验证RdbEngineSqlite类对SQLite特定错误的识别和处理能力

  private RdbEngineSqlite rdbEngine; // 被测试的SQLite数据库引擎实例，用于识别和处理SQLite特定的SQL错误

  private Connection connection; // JDBC连接对象，用于与SQLite数据库建立连接并执行SQL语句

  private Statement statement; // JDBC语句对象，用于执行SQL语句并获取结果

  private File dbFile; // 临时数据库文件对象，用于存储SQLite数据库文件

  @BeforeEach
  void setUp() throws SQLException, IOException { // 测试前置方法，在每个测试方法执行前初始化测试环境，包括创建临时数据库文件、建立连接和创建语句对象
    dbFile = File.createTempFile(getClass().getName(), ".db"); // 创建临时数据库文件，文件名基于当前类名，扩展名为.db
    connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath()); // 使用JDBC驱动建立与SQLite数据库的连接，连接字符串指定数据库文件的绝对路径
    statement = connection.createStatement(); // 创建Statement对象，用于执行SQL语句

    rdbEngine = new RdbEngineSqlite(); // 实例化RdbEngineSqlite对象，准备进行测试
  }

  @AfterEach
  void tearDown() throws SQLException { // 测试后置方法，在每个测试方法执行后清理测试环境，包括关闭数据库连接和删除临时数据库文件
    statement.close(); // 关闭Statement对象，释放相关资源
    connection.close(); // 关闭Connection对象，断开与数据库的连接

    boolean r = dbFile.delete(); // 删除临时数据库文件，返回值表示删除是否成功
    assertTrue(r); // 断言数据库文件删除成功，确保测试环境清理完整
  }

  private SQLException causeSyntaxError() { // 辅助方法，用于生成一个SQL语法错误异常，供测试方法使用
    return (SQLException) catchThrowable(() -> statement.executeUpdate("invalid sql")); // 执行一条无效的SQL语句，捕获并返回产生的SQLException异常
  }

  @Test
  void isDuplicateTableError_True() throws SQLException { // 测试方法，验证isDuplicateTableError方法能正确识别重复表错误
    statement.executeUpdate("create table t (c integer)"); // 创建一个名为t的表，包含一个整数类型的列c

    SQLException e =
        (SQLException) catchThrowable(() -> statement.executeUpdate("create table t (c integer)")); // 尝试再次创建同名的表，捕获产生的SQLException异常
    assertTrue(rdbEngine.isDuplicateTableError(e)); // 断言RdbEngineSqlite能正确识别这是一个重复表错误
  }

  @Test
  void isDuplicateTableError_False() { // 测试方法，验证isDuplicateTableError方法不会将非重复表错误误判为重复表错误
    assertFalse(rdbEngine.isDuplicateTableError(causeSyntaxError())); // 断言语法错误不会被误判为重复表错误
  }

  @Test
  void isDuplicateKeyError_True_OnPrimaryKeyConstraintViolation() throws SQLException { // 测试方法，验证isDuplicateKeyError方法能正确识别主键约束违反导致的重复键错误
    statement.executeUpdate("create table t (c1 integer, c2 integer, primary key (c1))"); // 创建表t，包含c1和c2两列，其中c1是主键
    statement.executeUpdate("insert into t values (1, 2)"); // 向表t中插入一条记录，c1值为1

    SQLException e =
        (SQLException) catchThrowable(() -> statement.executeUpdate("insert into t values (1, 3)")); // 尝试插入另一条记录，c1值仍为1，违反主键约束，捕获异常
    assertTrue(rdbEngine.isDuplicateKeyError(e)); // 断言RdbEngineSqlite能正确识别这是一个重复键错误（主键约束违反）
  }

  @Test
  void isDuplicateKeyError_True_OnUniqueConstraintViolation() throws SQLException { // 测试方法，验证isDuplicateKeyError方法能正确识别唯一约束违反导致的重复键错误
    statement.executeUpdate("create table t (c1 integer, c2 integer, unique (c1))"); // 创建表t，包含c1和c2两列，其中c1有唯一约束
    statement.executeUpdate("insert into t values (1, 2)"); // 向表t中插入一条记录，c1值为1

    SQLException e =
        (SQLException) catchThrowable(() -> statement.executeUpdate("insert into t values (1, 3)")); // 尝试插入另一条记录，c1值仍为1，违反唯一约束，捕获异常
    assertTrue(rdbEngine.isDuplicateKeyError(e)); // 断言RdbEngineSqlite能正确识别这是一个重复键错误（唯一约束违反）
  }

  @Test
  void isDuplicateKeyError_False() { // 测试方法，验证isDuplicateKeyError方法不会将非重复键错误误判为重复键错误
    assertFalse(rdbEngine.isDuplicateTableError(causeSyntaxError())); // 断言语法错误不会被误判为重复键错误
  }

  @Test
  void isUndefinedTableError_True() { // 测试方法，验证isUndefinedTableError方法能正确识别表不存在的错误
    SQLException e =
        (SQLException) catchThrowable(() -> statement.executeUpdate("select 1 from t404")); // 尝试从不存在的表t404中查询数据，捕获异常
    assertTrue(rdbEngine.isUndefinedTableError(e)); // 断言RdbEngineSqlite能正确识别这是一个表不存在的错误
  }

  @Test
  void isUndefinedTableError_False() { // 测试方法，验证isUndefinedTableError方法不会将非表不存在的错误误判为表不存在的错误
    assertFalse(rdbEngine.isUndefinedTableError(causeSyntaxError())); // 断言语法错误不会被误判为表不存在的错误
  }

  @Test
  void isConflict_True_SQLITE_BUSY_WhenUpdatingBeingDeletedTableInSeparateConnection()
      throws SQLException { // 测试方法，验证isConflict方法能正确识别SQLite的SQLITE_BUSY冲突错误，该错误发生在并发操作时
    statement.executeUpdate("create table t (c integer)"); // 创建表t，包含一个整数类型的列c
    statement.executeUpdate("insert into t values (1)"); // 向表t中插入一条记录，c值为1

    Connection connection2 = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath()); // 建立第二个数据库连接，模拟并发操作场景
    Statement statement2 = connection2.createStatement(); // 创建第二个Statement对象，用于执行并发操作

    statement.executeUpdate("begin"); // 在第一个连接中开始事务
    statement2.executeUpdate("begin"); // 在第二个连接中开始事务

    statement.executeUpdate("delete from t where c = 1"); // 在第一个连接中删除c=1的记录，但不提交事务

    SQLException e =
        (SQLException)
            catchThrowable(() -> statement2.executeUpdate("update t set c = c + 1 where c = 1")); // 在第二个连接中尝试更新被删除的记录，由于SQLite的锁机制，会产生SQLITE_BUSY错误
    assertTrue(rdbEngine.isConflict(e)); // 断言RdbEngineSqlite能正确识别这是一个冲突错误（SQLITE_BUSY）
  }

  @Test
  void isConflict_False() { // 测试方法，验证isConflict方法不会将非冲突错误误判为冲突错误
    assertFalse(rdbEngine.isConflict(causeSyntaxError())); // 断言语法错误不会被误判为冲突错误
  }

  @Test
  void throwIfInvalidNamespaceName_ShouldNotThrowAnyException() { // 测试方法，验证throwIfInvalidNamespaceName方法不会对有效的命名空间名称抛出异常
    assertThatCode(() -> rdbEngine.throwIfInvalidNamespaceName("a-b")).doesNotThrowAnyException(); // 断言包含连字符的有效命名空间名称不会抛出异常
  }

  @Test
  void
      throwIfInvalidNamespaceName_WhenContainsNamespaceSeparator_ShouldThrowIllegalArgumentException() { // 测试方法，验证throwIfInvalidNamespaceName方法会对包含命名空间分隔符的无效名称抛出IllegalArgumentException
    assertThatThrownBy(() -> rdbEngine.throwIfInvalidNamespaceName("a$b")) // 断言包含命名空间分隔符$的名称会抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }

  @Test
  void throwIfInvalidTableName_ShouldNotThrowAnyException() { // 测试方法，验证throwIfInvalidTableName方法不会对有效的表名抛出异常
    assertThatCode(() -> rdbEngine.throwIfInvalidTableName("a-b")).doesNotThrowAnyException(); // 断言包含连字符的有效表名不会抛出异常
  }

  @Test
  void
      throwIfInvalidTableName_WhenContainsNamespaceSeparator_ShouldThrowIllegalArgumentException() { // 测试方法，验证throwIfInvalidTableName方法会对包含命名空间分隔符的无效表名抛出IllegalArgumentException
    assertThatThrownBy(() -> rdbEngine.throwIfInvalidTableName("a$b")) // 断言包含命名空间分隔符$的表名会抛出IllegalArgumentException
        .isInstanceOf(IllegalArgumentException.class); // 验证抛出的异常类型为IllegalArgumentException
  }
}