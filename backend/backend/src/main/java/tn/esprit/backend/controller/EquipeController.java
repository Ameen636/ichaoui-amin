package tn.esprit.backend.controller;

import lombok.AllArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tn.esprit.backend.dto.EntrepriseDTO;
import tn.esprit.backend.dto.EquipeDTO;
import tn.esprit.backend.entity.Entreprise;
import tn.esprit.backend.entity.Equipe;
import tn.esprit.backend.service.IEquipeService;

import java.util.List;

@RestController
@RequestMapping("/equipe")
@AllArgsConstructor
@CrossOrigin(origins = "http://localhost:30080")
public class EquipeController {

    IEquipeService equipeService;

    @PostMapping("/add")
    public Equipe addEquipe(@RequestBody EquipeDTO equipeDto) {
        return equipeService.addEquipe(toEntity(equipeDto));
    }

    @PutMapping("/update")
    public Equipe updateEquipe(@RequestBody EquipeDTO equipeDto) {
        return equipeService.updateEquipe(toEntity(equipeDto));
    }

    @DeleteMapping("/delete/{id}")
    public void deleteEquipe(@PathVariable Long id) {
        equipeService.deleteEquipe(id);
    }

    @GetMapping("/get/{id}")
    public Equipe getEquipeById(@PathVariable Long id) {
        return equipeService.getEquipeById(id);
    }

    @GetMapping("/all")
    public List<Equipe> getAllEquipes() {
        return equipeService.getAllEquipes();
    }

    private Equipe toEntity(EquipeDTO dto) {
        if (dto == null) {
            return null;
        }
        Equipe entity = new Equipe();
        entity.setId(dto.getId());
        entity.setNom(dto.getNom());
        entity.setSpecialite(dto.getSpecialite());
        entity.setEntreprise(toEntreprise(dto.getEntreprise()));
        return entity;
    }

    private Entreprise toEntreprise(EntrepriseDTO dto) {
        if (dto == null) {
            return null;
        }
        Entreprise entity = new Entreprise();
        entity.setId(dto.getId());
        entity.setNom(dto.getNom());
        entity.setAdresse(dto.getAdresse());
        return entity;
    }
}
