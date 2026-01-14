package com.scalar.db.util; // 定义权限测试工具接口的包路径，位于com.scalar.db.util包下

public interface PermissionTestUtils { // 定义权限测试工具接口，用于在集成测试中创建和管理数据库用户权限，提供统一的权限操作标准

  void createNormalUser(String userName, String password); // 创建普通数据库用户方法，用于在测试环境中创建具有指定用户名和密码的普通用户账户以便进行权限验证测试

  void dropNormalUser(String userName); // 删除普通数据库用户方法，用于在测试完成后清理指定的普通用户账户以避免对后续测试造成影响

  void grantRequiredPermission(String userName); // 授予必需权限方法，为指定的普通用户授予执行测试所需的数据库权限如读写权限等

  void close(); // 关闭资源方法，用于释放该工具接口实现类所持有的数据库连接或其他资源确保测试环境清理干净
}