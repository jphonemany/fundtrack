# The Spring Boot API on Elastic Beanstalk (Java SE / Corretto 17), single instance with no
# load balancer to stay inside free-tier credits. CloudFront is the only public entry point.

data "aws_elastic_beanstalk_solution_stack" "corretto17" {
  most_recent = true
  name_regex  = "^64bit Amazon Linux 2023 (.*) running Corretto 17$"
}

# AWS-maintained list of CloudFront origin-facing IP ranges.
data "aws_ec2_managed_prefix_list" "cloudfront" {
  name = "com.amazonaws.global.cloudfront.origin-facing"
}

resource "aws_security_group" "api" {
  name        = "${var.project}-api"
  description = "API instances: HTTP only from CloudFront"
  vpc_id      = data.aws_vpc.default.id

  ingress {
    description     = "HTTP from CloudFront"
    from_port       = 80
    to_port         = 80
    protocol        = "tcp"
    prefix_list_ids = [data.aws_ec2_managed_prefix_list.cloudfront.id]
  }

  egress {
    from_port   = 0
    to_port     = 0
    protocol    = "-1"
    cidr_blocks = ["0.0.0.0/0"]
  }
}

# ---------- IAM ----------

data "aws_iam_policy_document" "ec2_assume" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["ec2.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "api_instance" {
  name               = "${var.project}-api-instance"
  assume_role_policy = data.aws_iam_policy_document.ec2_assume.json
}

resource "aws_iam_role_policy_attachment" "api_web_tier" {
  role       = aws_iam_role.api_instance.name
  policy_arn = "arn:aws:iam::aws:policy/AWSElasticBeanstalkWebTier"
}

# Least privilege: the app can read and write objects in the attachments bucket only.
resource "aws_iam_role_policy" "api_attachments" {
  name = "attachments-bucket"
  role = aws_iam_role.api_instance.id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect   = "Allow"
      Action   = ["s3:GetObject", "s3:PutObject"]
      Resource = "${aws_s3_bucket.attachments.arn}/*"
    }]
  })
}

resource "aws_iam_instance_profile" "api" {
  name = "${var.project}-api"
  role = aws_iam_role.api_instance.name
}

data "aws_iam_policy_document" "eb_assume" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["elasticbeanstalk.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "eb_service" {
  name               = "${var.project}-eb-service"
  assume_role_policy = data.aws_iam_policy_document.eb_assume.json
}

resource "aws_iam_role_policy_attachment" "eb_health" {
  role       = aws_iam_role.eb_service.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSElasticBeanstalkEnhancedHealth"
}

resource "aws_iam_role_policy_attachment" "eb_updates" {
  role       = aws_iam_role.eb_service.name
  policy_arn = "arn:aws:iam::aws:policy/AWSElasticBeanstalkManagedUpdatesCustomerRolePolicy"
}

# ---------- Elastic Beanstalk ----------

resource "aws_elastic_beanstalk_application" "api" {
  name        = var.project
  description = "FundTrack funding request API"
}

locals {
  eb_settings = [
    { namespace = "aws:elasticbeanstalk:environment", name = "EnvironmentType", value = "SingleInstance" },
    { namespace = "aws:elasticbeanstalk:environment", name = "ServiceRole", value = aws_iam_role.eb_service.name },
    { namespace = "aws:autoscaling:launchconfiguration", name = "InstanceType", value = var.instance_type },
    { namespace = "aws:autoscaling:launchconfiguration", name = "IamInstanceProfile", value = aws_iam_instance_profile.api.name },
    { namespace = "aws:autoscaling:launchconfiguration", name = "SecurityGroups", value = aws_security_group.api.id },
    { namespace = "aws:autoscaling:launchconfiguration", name = "DisableIMDSv1", value = "true" },
    { namespace = "aws:elasticbeanstalk:application", name = "Application Healthcheck URL", value = "/actuator/health" },
    { namespace = "aws:elasticbeanstalk:healthreporting:system", name = "SystemType", value = "enhanced" },
    { namespace = "aws:elasticbeanstalk:cloudwatch:logs", name = "StreamLogs", value = "true" },
    { namespace = "aws:elasticbeanstalk:cloudwatch:logs", name = "RetentionInDays", value = "7" },
    { namespace = "aws:elasticbeanstalk:cloudwatch:logs", name = "DeleteOnTerminate", value = "true" },
    { namespace = "aws:elasticbeanstalk:managedactions", name = "ManagedActionsEnabled", value = "true" },
    { namespace = "aws:elasticbeanstalk:managedactions", name = "PreferredStartTime", value = "Sun:09:00" },
    { namespace = "aws:elasticbeanstalk:managedactions:platformupdate", name = "UpdateLevel", value = "minor" },

    # Application configuration (read by application-prod.yml)
    { namespace = "aws:elasticbeanstalk:application:environment", name = "SPRING_PROFILES_ACTIVE", value = "prod" },
    { namespace = "aws:elasticbeanstalk:application:environment", name = "PORT", value = "5000" },
    { namespace = "aws:elasticbeanstalk:application:environment", name = "AWS_REGION", value = var.region },
    { namespace = "aws:elasticbeanstalk:application:environment", name = "DB_HOST", value = aws_db_instance.postgres.address },
    { namespace = "aws:elasticbeanstalk:application:environment", name = "DB_NAME", value = aws_db_instance.postgres.db_name },
    { namespace = "aws:elasticbeanstalk:application:environment", name = "DB_USERNAME", value = aws_db_instance.postgres.username },
    { namespace = "aws:elasticbeanstalk:application:environment", name = "DB_PASSWORD", value = aws_ssm_parameter.db_password.value },
    { namespace = "aws:elasticbeanstalk:application:environment", name = "JWT_SECRET", value = aws_ssm_parameter.jwt_secret.value },
    { namespace = "aws:elasticbeanstalk:application:environment", name = "ATTACHMENTS_BUCKET", value = aws_s3_bucket.attachments.id },
    { namespace = "aws:elasticbeanstalk:application:environment", name = "SEED_DEMO", value = tostring(var.seed_demo_data) },
  ]
}

resource "aws_elastic_beanstalk_environment" "api" {
  name                = "${var.project}-api"
  application         = aws_elastic_beanstalk_application.api.name
  solution_stack_name = data.aws_elastic_beanstalk_solution_stack.corretto17.name
  tier                = "WebServer"

  dynamic "setting" {
    for_each = local.eb_settings
    content {
      namespace = setting.value.namespace
      name      = setting.value.name
      value     = setting.value.value
    }
  }

  # GitHub Actions deploys new versions; do not let Terraform roll them back.
  lifecycle {
    ignore_changes = [version_label]
  }
}
