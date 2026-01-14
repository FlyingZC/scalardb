package com.scalar.db.storage.jdbc; // JDBC存储引擎的包路径，包含各种关系数据库引擎的实现

import java.sql.Driver; // 导入JDBC驱动接口，用于获取特定数据库的驱动实例

class RdbEngineYugabyte extends RdbEnginePostgresql { // RdbEngineYugabyte类：YugabyteDB数据库引擎实现，继承自PostgreSQL引擎，因为YugabyteDB兼容PostgreSQL协议
  @Override // 重写父类方法，提供YugabyteDB特定的驱动实例
  public Driver getDriver() { // 获取YugabyteDB的JDBC驱动实例，用于建立数据库连接
    return new com.yugabyte.Driver(); // 返回YugabyteDB官方驱动的实例，该驱动实现了JDBC标准接口
  }
} // 结束RdbEngineYugabyte类的定义
