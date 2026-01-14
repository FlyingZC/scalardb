package com.scalar.db.dataloader.cli;

import com.scalar.db.dataloader.cli.command.dataexport.ExportCommand;
import com.scalar.db.dataloader.cli.command.dataimport.ImportCommand;
import picocli.CommandLine;

/** The main class to start the ScalarDB Data loader CLI tool */ // 这是ScalarDB数据加载器CLI工具的主类，负责启动CLI应用程序
@CommandLine.Command(
    description = "ScalarDB Data Loader CLI", // 命令行工具的描述信息
    mixinStandardHelpOptions = true, // 启用标准的帮助选项（如--help和--version）
    version = "1.0", // CLI工具的版本号
    subcommands = {ImportCommand.class, ExportCommand.class}) // 支持的子命令：导入和导出命令
public class DataLoaderCli { // ScalarDB数据加载器CLI的主入口类，使用Picocli框架构建命令行界面

  /**
   * Main method to start the ScalarDB Data Loader CLI tool
   *
   * @param args the command line arguments
   */ // 主方法，用于启动ScalarDB数据加载器CLI工具
  public static void main(String[] args) { // 程序的主入口方法，接收命令行参数
    int exitCode = // 定义退出码变量，用于存储命令执行后的退出状态
        new CommandLine(new DataLoaderCli()) // 创建Picocli的CommandLine实例，传入DataLoaderCli对象作为主命令
            .setCaseInsensitiveEnumValuesAllowed(true) // 设置枚举值不区分大小写，提升用户体验
            .execute(args); // 执行命令行参数解析和命令执行
    System.exit(exitCode); // 根据退出码退出程序，0表示成功，非0表示失败
  } // main方法结束
} // DataLoaderCli类定义结束
