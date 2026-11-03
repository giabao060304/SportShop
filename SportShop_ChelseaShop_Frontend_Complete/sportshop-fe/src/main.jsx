import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import App from './App';
import { AuthProvider, CartProvider, ShopProvider, ToastProvider } from './state';
import './styles.css';
import './sportshop-premium.css';
import './sportshop-reference-pages.css';
import './Home_Sporty_Glow.css';
ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <BrowserRouter>
      <ToastProvider>
        <ShopProvider>
          <AuthProvider>
            <CartProvider>
              <App />
            </CartProvider>
          </AuthProvider>
        </ShopProvider>
      </ToastProvider>
    </BrowserRouter>
  </React.StrictMode>,
);

import './chelsea-shop.css';
