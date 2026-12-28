import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import './assets/styles/main.css';
import './assets/styles/bread-sprite.css';
import './assets/styles/bread-sprite.css';
import './assets/styles/drink-sprite.css';
import App from './App';

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <App />
  </StrictMode>
);
