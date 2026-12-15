import {readFileSync} from 'node:fs';
import {initializeTestEnvironment,assertFails,assertSucceeds} from '@firebase/rules-unit-testing';
import {doc, collection, getDoc, getDocs, setDoc, deleteDoc, updateDoc} from 'firebase/firestore';

// Never target a live project. This script requires the local Firestore emulator.
if(!process.env.FIRESTORE_EMULATOR_HOST) throw new Error('Firestore emulator required');
const env=await initializeTestEnvironment({projectId:'demo-pls-profile',firestore:{rules:readFileSync(new URL('../../firebase/firestore.rules',import.meta.url),'utf8')}});
let count=0;
async function allowed(p){await assertSucceeds(p);count++}
async function denied(p){await assertFails(p);count++}
const a=env.authenticatedContext('adult-a',{email_verified:true}).firestore();
const b=env.authenticatedContext('adult-b',{email_verified:true}).firestore();
const unverified=env.authenticatedContext('adult-a',{email_verified:false}).firestore();
const phone=env.authenticatedContext('adult-phone',{phone_number:'+16505553434'}).firestore();
const guest=env.unauthenticatedContext().firestore();
const profile={displayName:'Test adult',age:'40',schema:1};
try {
 await env.clearFirestore();
 await allowed(setDoc(doc(phone,'plsProfiles/adult-phone'),profile));
 await allowed(getDoc(doc(phone,'plsProfiles/adult-phone')));
 await denied(getDoc(doc(phone,'plsProfiles/adult-a')));
 await denied(setDoc(doc(guest,'plsProfiles/adult-a'),profile));
 await denied(setDoc(doc(unverified,'plsProfiles/adult-a'),profile));
 await allowed(setDoc(doc(a,'plsProfiles/adult-a'),profile));
 await allowed(getDoc(doc(a,'plsProfiles/adult-a')));
 await denied(getDoc(doc(b,'plsProfiles/adult-a')));
 await denied(getDoc(doc(unverified,'plsProfiles/adult-a')));
 await denied(getDoc(doc(guest,'plsProfiles/adult-a')));
 await denied(getDocs(collection(a,'plsProfiles')));
 await denied(updateDoc(doc(b,'plsProfiles/adult-a'),{displayName:'Other'}));
 await denied(updateDoc(doc(a,'plsProfiles/adult-a'),{healthGoal:'Sensitive'}));
 await denied(updateDoc(doc(a,'plsProfiles/adult-a'),{age:'17'}));
 await denied(updateDoc(doc(a,'plsProfiles/adult-a'),{age:'018'}));
 await denied(updateDoc(doc(a,'plsProfiles/adult-a'),{displayName:'  '}));
 await denied(updateDoc(doc(a,'plsProfiles/adult-a'),{schema:2}));
 await allowed(updateDoc(doc(a,'plsProfiles/adult-a'),{age:''}));
 await denied(setDoc(doc(a,'plsProfiles/adult-a/transactions/test'),{amount:500}));
 await denied(setDoc(doc(a,'healthRecords/adult-a'),{bloodPressure:120}));
 await allowed(setDoc(doc(b,'plsProfiles/adult-b'),profile));
 await denied(deleteDoc(doc(b,'plsProfiles/adult-a')));
 await allowed(deleteDoc(doc(a,'plsProfiles/adult-a')));
 // Existing vault rules retained, not broadened.
 await allowed(setDoc(doc(a,'vaults/adult-a'),{state:'active',days:30}));
 await denied(getDoc(doc(b,'vaults/adult-a')));
 console.log(`${count} Firestore emulator rule assertions passed`);
} finally {await env.cleanup()}
