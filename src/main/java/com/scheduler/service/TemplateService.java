package com.scheduler.service;

import com.scheduler.model.JobTemplate;
import com.scheduler.repository.TemplateRepository;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

@Service
public class TemplateService {
    private final TemplateRepository templateRepository;
    public TemplateService(TemplateRepository templateRepository) { this.templateRepository = templateRepository; }
    public List<JobTemplate> findAll() { return templateRepository.findAll(); }
    public Optional<JobTemplate> findById(Long id) { return templateRepository.findById(id); }
    public JobTemplate save(JobTemplate t) { return templateRepository.save(t); }
    public void delete(Long id) { templateRepository.deleteById(id); }
}
