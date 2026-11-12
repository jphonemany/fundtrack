output "site_url" {
  description = "Public HTTPS URL of the app."
  value       = "https://${aws_cloudfront_distribution.site.domain_name}"
}

# Copy the values below into GitHub: Settings > Secrets and variables > Actions > Variables.
output "github_variables" {
  description = "Repository variables used by .github/workflows/deploy.yml."
  value = {
    AWS_REGION         = var.region
    AWS_ROLE_ARN       = aws_iam_role.github_deploy.arn
    EB_APPLICATION     = aws_elastic_beanstalk_application.api.name
    EB_ENVIRONMENT     = aws_elastic_beanstalk_environment.api.name
    ARTIFACT_BUCKET    = aws_s3_bucket.artifacts.id
    FRONTEND_BUCKET    = aws_s3_bucket.frontend.id
    CF_DISTRIBUTION_ID = aws_cloudfront_distribution.site.id
  }
}
