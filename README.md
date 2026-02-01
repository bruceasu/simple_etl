# 定义 exit code 语义
| Exit Code | 含义                       | EventBridge / CW 行为 |
| --------- | ------------------------ | ------------------- |
| 0         | 成功                       | 正常                  |
| 1         | CLI / 参数错误               | 告警（低级）              |
| 2         | 业务失败（数据 / SQL / 校验失败）    | 告警                  |
| 3         | 系统失败（DB down / 网络 / OOM） | 紧急告警                |


# systemd service + timer：什么时候才需要？
## 示例（EC2）：
### /etc/systemd/system/daily-etl.service
```ini
[Service]
ExecStart=/usr/bin/java -jar /opt/daily-etl.jar
Restart=on-failure
```

### /etc/systemd/system/daily-etl.timer
```ini
[Timer]
OnCalendar=*-*-* 02:00:00
```

# ECS Task Definition + EventBridge Cron 示例
## 1️⃣ Dockerfile（极简）
```dockerfile
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY target/daily-etl.jar app.jar
ENTRYPOINT ["java","-jar","/app/app.jar"]
```

## 2️⃣ ECS Task Definition（核心字段）
```json
{
  "family": "daily-etl-task",
  "networkMode": "awsvpc",
  "requiresCompatibilities": ["FARGATE"],
  "cpu": "1024",
  "memory": "2048",
  "containerDefinitions": [
    {
      "name": "daily-etl",
      "image": "123456789012.dkr.ecr.ap-northeast-1.amazonaws.com/daily-etl:latest",
      "essential": true,
      "command": [
        "run-dag",
        "2026-01-28",
        "--roots=daily_stmt,refund_stmt"
      ],
      "environment": [
        { "name": "SPRING_PROFILES_ACTIVE", "value": "prod" }
      ],
      "logConfiguration": {
        "logDriver": "awslogs",
        "options": {
          "awslogs-group": "/ecs/daily-etl",
          "awslogs-region": "ap-northeast-1",
          "awslogs-stream-prefix": "etl"
        }
      }
    }
  ]
}

```


command 就是 CLI 参数，对应 CommandLineRunner args

3️⃣ EventBridge Cron Rule
```json
{
  "ScheduleExpression": "cron(0 2 * * ? *)",
  "Target": {
    "Arn": "arn:aws:ecs:ap-northeast-1:123456789012:cluster/prod",
    "RoleArn": "arn:aws:iam::123456789012:role/EventBridgeEcsRole",
    "EcsParameters": {
      "TaskDefinitionArn": "daily-etl-task",
      "LaunchType": "FARGATE",
      "NetworkConfiguration": {
        "awsvpcConfiguration": {
          "Subnets": ["subnet-xxx"],
          "AssignPublicIp": "DISABLED"
        }
      }
    }
  }
}
```

行为：
- 02:00 触发
- 启动一个 ECS Task
- Task 退出 = job 完成
- exit code ≠ 0 → EventBridge / CloudWatch 告警

## 最小权限：Task Role 只读 Secret（精确到 ARN）
```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "ReadOnlySpecificSecrets",
      "Effect": "Allow",
      "Action": [
        "secretsmanager:GetSecretValue",
        "secretsmanager:DescribeSecret"
      ],
      "Resource": [
        "arn:aws:secretsmanager:ap-northeast-1:123456789012:secret:etl-meta-db-*",
        "arn:aws:secretsmanager:ap-northeast-1:123456789012:secret:etl-biz-db-*"
      ]
    }
  ]
}

```

## 如果你的 Secret 用了 KMS 自定义 key（不是默认 aws/secretsmanager），还要加：
```json
{
  "Sid": "DecryptSecretKmsKey",
  "Effect": "Allow",
  "Action": ["kms:Decrypt"],
  "Resource": ["arn:aws:kms:ap-northeast-1:123456789012:key/<your-kms-key-id>"]
}

```
## JVM 参数（容器内）
```
-XX:+UseContainerSupport
-XX:MaxRAMPercentage=75
-XX:InitialRAMPercentage=50
```