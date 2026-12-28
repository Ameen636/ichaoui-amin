package tn.esprit.backend.controller;

import lombok.AllArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tn.esprit.backend.dto.ProjetDTO;
import tn.esprit.backend.entity.Projet;
import tn.esprit.backend.service.IProjetService;

import java.util.List;

@RestController
@RequestMapping("/projet")
@AllArgsConstructor
@CrossOrigin(origins = "http://localhost:30080")
public class ProjetController {

    IProjetService projetService;

    @PostMapping("/add")
    public Projet addProjet(@RequestBody ProjetDTO projetDto) {
        return projetService.addProjet(toEntity(projetDto));
    }

    @PutMapping("/update")
    public Projet updateProjet(@RequestBody ProjetDTO projetDto) {
        return projetService.updateProjet(toEntity(projetDto));
    }

    @DeleteMapping("/delete/{id}")
    public void deleteProjet(@PathVariable Long id) {
        projetService.deleteProjet(id);
    }

    @GetMapping("/get/{id}")
    public Projet getProjetById(@PathVariable Long id) {
        return projetService.getProjetById(id);
    }

    @GetMapping("/all")
    public List<Projet> getAllProjets() {
        return projetService.getAllProjets();
    }

    private Projet toEntity(ProjetDTO dto) {
        if (dto == null) {
            return null;
        }
        Projet entity = new Projet();
        entity.setId(dto.getId());
        entity.setSujet(dto.getSujet());
        return entity;
    }
}
