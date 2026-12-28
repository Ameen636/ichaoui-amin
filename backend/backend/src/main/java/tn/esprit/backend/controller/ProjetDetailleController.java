package tn.esprit.backend.controller;

import lombok.AllArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tn.esprit.backend.dto.ProjetDTO;
import tn.esprit.backend.dto.ProjetDetailleDTO;
import tn.esprit.backend.entity.Projet;
import tn.esprit.backend.entity.ProjetDetaille;
import tn.esprit.backend.service.IProjetDetailleService;

import java.util.List;

@RestController
@RequestMapping("/projet-detaille")
@AllArgsConstructor
@CrossOrigin(origins = "http://localhost:30080")
public class ProjetDetailleController {

    IProjetDetailleService projetDetailleService;

    @PostMapping("/add")
    public ProjetDetaille addProjetDetaille(@RequestBody ProjetDetailleDTO projetDetailleDto) {
        return projetDetailleService.addProjetDetaille(toEntity(projetDetailleDto));
    }

    @PutMapping("/update")
    public ProjetDetaille updateProjetDetaille(@RequestBody ProjetDetailleDTO projetDetailleDto) {
        return projetDetailleService.updateProjetDetaille(toEntity(projetDetailleDto));
    }

    @DeleteMapping("/delete/{id}")
    public void deleteProjetDetaille(@PathVariable Long id) {
        projetDetailleService.deleteProjetDetaille(id);
    }

    @GetMapping("/get/{id}")
    public ProjetDetaille getProjetDetailleById(@PathVariable Long id) {
        return projetDetailleService.getProjetDetailleById(id);
    }

    @GetMapping("/all")
    public List<ProjetDetaille> getAllProjetsDetailles() {
        return projetDetailleService.getAllProjetsDetailles();
    }

    private ProjetDetaille toEntity(ProjetDetailleDTO dto) {
        if (dto == null) {
            return null;
        }
        ProjetDetaille entity = new ProjetDetaille();
        entity.setId(dto.getId());
        entity.setDescription(dto.getDescription());
        entity.setTechnologie(dto.getTechnologie());
        entity.setCoutProvisoire(dto.getCoutProvisoire());
        entity.setDateDebut(dto.getDateDebut());
        entity.setProjet(toProjet(dto.getProjet()));
        return entity;
    }

    private Projet toProjet(ProjetDTO dto) {
        if (dto == null) {
            return null;
        }
        Projet entity = new Projet();
        entity.setId(dto.getId());
        entity.setSujet(dto.getSujet());
        return entity;
    }
}
