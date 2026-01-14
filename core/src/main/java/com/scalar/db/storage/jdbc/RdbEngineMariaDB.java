package com.scalar.db.storage.jdbc;

import com.scalar.db.io.DataType;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.JDBCType;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Map;
import javax.annotation.Nullable;

class RdbEngineMariaDB extends RdbEngineMysql { // MariaDB 数据库引擎实现类，继承自 MySQL 引擎实现，用于处理 MariaDB 数据库特有的行为和配置差异
  @Override
  public Driver getDriver() { // 获取 MariaDB 的 JDBC 驱动实例
    return new org.mariadb.jdbc.Driver(); // 返回 MariaDB 官方 JDBC 驱动对象，用于建立与 MariaDB 数据库的连接
  }

  @Override
  DataType getDataTypeForScalarDbInternal( // 将 JDBC 类型映射为 ScalarDB 内部数据类型，处理 MariaDB 特有的类型映射逻辑
      JDBCType type, // JDBC 类型枚举值，表示数据库列的 JDBC 类型
      String typeName, // 数据库特定的类型名称字符串，如 TINYINT、VARCHAR 等
      int columnSize, // 列的大小或长度，如 VARCHAR(255) 中的 255
      int digits, // 小数位数或精度，适用于 DECIMAL、NUMERIC 等类型
      String columnDescription, // 列的描述信息，可能包含额外的类型细节
      @Nullable DataType overrideDataType) { // 可选的覆盖数据类型，如果提供则优先使用此类型
    if (type == JDBCType.BOOLEAN) { // 判断 JDBC 类型是否为 BOOLEAN 类型
      // MariaDB JDBC driver maps TINYINT(1) type as a BOOLEAN JDBC type which differs from the
      // MySQL driver which maps it to a BIT type.
      return DataType.BOOLEAN; // 直接返回 BOOLEAN 类型，因为 MariaDB 驱动将 TINYINT(1) 映射为 BOOLEAN，与 MySQL 驱动将其映射为 BIT 不同
    } else { // 如果不是 BOOLEAN 类型
      return super.getDataTypeForScalarDbInternal( // 调用父类 MySQL 引擎的类型映射方法处理其他类型
          type, typeName, columnSize, digits, columnDescription, overrideDataType); // 传递所有参数给父类方法进行通用类型映射
    }
  }

  @Override
  public Map<String, String> getConnectionProperties(JdbcConfig config) { // 获取 MariaDB 连接属性配置
    return Collections.emptyMap(); // 返回空的连接属性映射，表示 MariaDB 不需要特殊的连接属性配置
  }

  @Override
  public void setConnectionToReadOnly(Connection connection, boolean readOnly) throws SQLException { // 设置数据库连接的只读状态
    connection.setReadOnly(readOnly); // 调用 JDBC 连接对象的 setReadOnly 方法设置只读状态，用于控制连接的事务行为
  }
}
