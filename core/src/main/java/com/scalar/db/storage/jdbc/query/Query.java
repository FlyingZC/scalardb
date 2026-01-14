package com.scalar.db.storage.jdbc.query;

import java.sql.PreparedStatement;
import java.sql.SQLException;

public interface Query { // JDBC查询接口，定义了SQL查询的基本契约，用于在JDBC存储层中封装SQL语句和参数绑定逻辑
  String sql(); // 返回要执行的SQL语句字符串，该方法由具体查询实现类提供完整的SQL文本

  void bind(PreparedStatement preparedStatement) throws SQLException; // 将查询参数绑定到预处理语句中，preparedStatement是JDBC预处理语句对象，用于设置参数值并防止SQL注入，可能抛出SQLException表示绑定过程中的数据库错误
}
