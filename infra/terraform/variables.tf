variable "project" {
  description = "Name prefix for every resource."
  type        = string
  default     = "fundtrack"
}

variable "region" {
  description = "AWS region to deploy into."
  type        = string
  default     = "us-east-1"
}

variable "budget_email" {
  description = "Email address that receives AWS cost alerts."
  type        = string
}

variable "monthly_budget_usd" {
  description = "Monthly spend that triggers an alert email."
  type        = number
  default     = 5
}

variable "github_repo" {
  description = "GitHub repository allowed to deploy, as owner/name (for example jsmith/fundtrack)."
  type        = string
}

variable "instance_type" {
  description = "EC2 instance type for the API (Elastic Beanstalk single instance)."
  type        = string
  default     = "t3.micro"
}

variable "db_instance_class" {
  description = "RDS instance class."
  type        = string
  default     = "db.t4g.micro"
}

variable "seed_demo_data" {
  description = "Load fictional demo users and requests on first start."
  type        = bool
  default     = true
}
