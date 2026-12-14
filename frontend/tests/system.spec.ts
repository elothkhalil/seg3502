import {test,expect,Page} from '@playwright/test';
async function login(page:Page,email:string){await page.goto(process.env.APP_URL||'http://127.0.0.1:4200');await page.getByRole('button',{name:'Connexion',exact:true}).click();await page.getByLabel('Adresse courriel',{exact:true}).fill(email);await page.getByLabel('Mot de passe',{exact:true}).fill('CairnDemo2026!');await page.getByRole('button',{name:'Se connecter →',exact:true}).click();await expect(page.getByRole('button',{name:'Déconnexion',exact:true})).toBeVisible();}

test('Parcours complet : visiteurs, membre, organisateur, administrateur, carte et panne météo',async({browser})=>{
 const visitor=await browser.newContext({timezoneId:'America/Toronto'});const member=await visitor.newPage();
 const organizerContext=await browser.newContext({timezoneId:'America/Toronto'});const organizer=await organizerContext.newPage();
 const adminContext=await browser.newContext({timezoneId:'America/Toronto'});const admin=await adminContext.newPage();
 const newcomerContext=await browser.newContext({timezoneId:'America/Toronto'});const newcomer=await newcomerContext.newPage();
 const base=process.env.APP_URL||'http://127.0.0.1:4200';
 for(const p of [member,organizer,admin,newcomer])await p.goto(base);
 await expect(member.getByRole('heading',{name:'Les sorties à venir'})).toBeVisible();await expect(member.locator('.hike-card')).toHaveCount(3);await expect(member.locator('.leaflet-overlay-pane path').first()).toBeAttached();
 await member.screenshot({path:'test-results/01-accueil.png',fullPage:true});
 // A visitor becomes a real persisted member through the public invitation form.
 await newcomer.getByRole('button',{name:'Rejoindre Cairn ↗'}).click();
 await newcomer.getByLabel('Code d’invitation',{exact:true}).fill(process.env.INVITATION_CODE||'CAIRN-2026-A');
 await newcomer.getByLabel('Adresse courriel',{exact:true}).fill('nouveau@cairn.test');await newcomer.getByLabel('Mot de passe',{exact:true}).fill('CairnDemo2026!');
 await newcomer.getByLabel('Nom complet',{exact:true}).fill('Alex Tremblay');await newcomer.getByLabel('Téléphone',{exact:true}).fill('6135550123');await newcomer.getByLabel('Date de naissance',{exact:true}).fill('1992-05-10');
 await newcomer.getByLabel('Adresse domiciliaire',{exact:true}).fill('Ottawa');await newcomer.getByLabel('Contact d’urgence',{exact:true}).fill('Contact Alex');await newcomer.getByLabel('Téléphone d’urgence',{exact:true}).fill('6135550198');
 await newcomer.getByLabel('J’accepte la décharge de responsabilité.').check();await newcomer.getByRole('button',{name:'Créer mon compte →'}).click();await expect(newcomer.getByRole('heading',{name:'Connexion',exact:true})).toBeVisible();
 await login(organizer,'organisateur@cairn.test');await organizer.getByRole('button',{name:'Organiser',exact:true}).click();await organizer.getByRole('button',{name:'+ Créer une randonnée'}).click();
 await organizer.getByLabel('Titre',{exact:true}).fill('Sortie de validation complète');await organizer.getByLabel('Description',{exact:true}).fill('Rendez-vous sur la carte, données CCN, places limitées.');await organizer.getByLabel('Capacité du groupe').fill('1');
 const map=organizer.locator('.map-panel .map-host');await map.click({position:{x:150,y:160}});await expect(organizer.locator('.coordinates')).toBeVisible();
 await organizer.screenshot({path:'test-results/02-creation-carte.png',fullPage:true});await organizer.getByRole('button',{name:'Publier la randonnée →'}).click();await expect(organizer.getByRole('heading',{name:'Sortie de validation complète',exact:true})).toBeVisible();
 await login(member,'randonneur@cairn.test');const card=member.locator('.hike-card').filter({has:member.getByRole('heading',{name:'Sortie de validation complète'})});await card.getByRole('button',{name:/Voir la randonnée/}).click();await member.getByRole('button',{name:'Confirmer mon inscription →'}).click();await expect(member.getByRole('status')).toContainText('place est confirmée');
 await member.getByRole('button',{name:'Mes inscriptions',exact:true}).click();await expect(member.locator('.booking-row').filter({hasText:'Sortie de validation complète'})).toContainText('Confirmée');
 await member.screenshot({path:'test-results/03-inscription.png',fullPage:true});
 // The same complete hike can be joined from an authenticated waiting-list filter.
 await login(newcomer,'nouveau@cairn.test');await newcomer.getByLabel('Inclure les complètes').check();await newcomer.getByRole('button',{name:'Rechercher',exact:true}).click();
 const waitcard=newcomer.locator('.hike-card').filter({has:newcomer.getByRole('heading',{name:'Sortie de validation complète'})});await waitcard.getByRole('button',{name:/Voir la randonnée/}).click();await newcomer.getByRole('button',{name:'Rejoindre la liste d’attente →'}).click();await expect(newcomer.getByRole('status')).toContainText('position 1');
 await member.getByRole('button',{name:'Annuler mon inscription',exact:true}).click();await newcomer.getByRole('button',{name:'Mes inscriptions',exact:true}).click();await expect(newcomer.locator('.booking-row')).toContainText('Confirmée');
 // Personal profile update.
 await member.getByRole('button',{name:/Camille Roy/}).click();await member.getByLabel('Téléphone',{exact:true}).fill('6135550144');await member.getByRole('button',{name:'Enregistrer mon profil'}).click();await expect(member.getByRole('status')).toContainText('profil a été mis à jour');
 // Administrative membership, certification and reports.
 await login(admin,'admin@cairn.test');await admin.getByRole('button',{name:'Administration',exact:true}).click();let row=admin.getByRole('row').filter({hasText:'Alex Tremblay'});await row.getByRole('button',{name:'Gérer',exact:true}).click();await admin.getByLabel('Statut d’adhésion').selectOption('SUSPENDED');await admin.getByRole('button',{name:'Mettre à jour l’adhésion'}).click();await expect(row).toContainText('Suspendue');
 await row.getByRole('button',{name:'Gérer',exact:true}).click();await admin.getByLabel('Statut d’adhésion').selectOption('ACTIVE');await admin.getByRole('button',{name:'Mettre à jour l’adhésion'}).click();
 await row.getByRole('button',{name:'Gérer',exact:true}).click();await admin.getByLabel('Numéro de certificat').fill('E2E-100');await admin.getByRole('button',{name:'Enregistrer la certification'}).click();await expect(row).toContainText('E2E-100');
 await admin.getByRole('button',{name:'Utilisation des sentiers'}).click();await admin.getByRole('button',{name:'Générer le rapport'}).click();await expect(admin.locator('.stats-grid')).toBeVisible();
 await admin.screenshot({path:'test-results/04-rapport.png',fullPage:true});
 // Close and reminder are both scheduled application commands; a real unreachable URL is used.
 await admin.getByRole('button',{name:'Traitements et démonstration'}).click();await admin.getByRole('button',{name:'Simuler une panne météo'}).click();await admin.getByRole('button',{name:'Avancer de 24 h'}).click();await admin.getByRole('button',{name:'Avancer de 24 h'}).click();await admin.getByRole('button',{name:'Exécuter les traitements'}).click();await expect(admin.getByText('Indisponible : rappel sans avertissement')).toBeVisible();
 await expect(admin.locator('.notification-panel')).toContainText('REMINDER');await expect(admin.locator('.notification-panel')).not.toContainText('Warning:');
 await admin.screenshot({path:'test-results/05-panne-meteo-rappel.png',fullPage:true});
 await admin.getByRole('button',{name:'Avancer de 12 h'}).click();await admin.getByRole('button',{name:'Exécuter les traitements'}).click();await organizer.getByRole('button',{name:'Organiser',exact:true}).click();await expect(organizer.locator('.booking-row').filter({hasText:'Sortie de validation complète'})).toContainText('Fermée');
 // A closed event can still be cancelled by its organizer before its beginning.
 await organizer.locator('.booking-row').filter({hasText:'Sortie de validation complète'}).getByRole('button',{name:'Annuler la randonnée',exact:true}).click();await organizer.getByLabel('Motif d’annulation').fill('Validation de l’annulation et des notifications');await organizer.getByRole('button',{name:'Confirmer l’annulation'}).click();await expect(organizer.locator('.booking-row').filter({hasText:'Sortie de validation complète'})).toContainText('Annulée');
 await newcomer.getByRole('button',{name:'Mes inscriptions',exact:true}).click();await expect(newcomer.locator('.booking-row')).toContainText('Annulée');
 await member.getByRole('button',{name:'Déconnexion',exact:true}).click();await expect(member.getByRole('button',{name:'Connexion',exact:true})).toBeVisible();
 await Promise.all([visitor.close(),organizerContext.close(),adminContext.close(),newcomerContext.close()]);
});
